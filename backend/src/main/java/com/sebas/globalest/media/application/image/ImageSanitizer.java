package com.sebas.globalest.media.application.image;

import com.sebas.globalest.media.domain.exception.InvalidImageException;
import com.sebas.globalest.media.domain.model.PhotoSize;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Qué es: el limpiador de imágenes.
 *
 * <p>Para qué sirve: evita guardar archivos peligrosos disfrazados de foto.
 *
 * <p>Por dentro: no busca virus: reconstruye la imagen. Lee los píxeles, los pinta en un lienzo nuevo
 * y guarda ese lienzo. Todo lo que no era dibujo (código escondido, ubicación GPS, etc.) se queda
 * fuera. De ese mismo lienzo salen las copias pequeñas de PhotoSize, así que la foto se abre una sola vez.
 */
public final class ImageSanitizer {

    public static final int MAX_BYTES = 5 * 1024 * 1024;
    public static final int MAX_DIMENSION = 4096;
    public static final long MAX_PIXELS = 12_000_000L;
    private static final float REDUCED_QUALITY = 0.78f;

    private enum Format {
        PNG, JPEG, WEBP
    }

    public record SanitizedImage(
            byte[] bytes,
            String extension,
            String contentType,
            int width,
            int height,
            Map<PhotoSize, byte[]> reduced
    ) {
    }

    private ImageSanitizer() {
    }

    // sanitize, se nutre de ImageIO (CDR pixel re-encoding) para enviar (SanitizedImage) a -> PhotoService
    public static SanitizedImage sanitize(byte[] rawBytes) {
        if (rawBytes == null || rawBytes.length == 0) {
            throw new InvalidImageException("El archivo de imagen no puede estar vacío.");
        }
        if (rawBytes.length > MAX_BYTES) {
            throw new InvalidImageException("La imagen supera el tamaño máximo permitido de 5 MB.");
        }

        // El tipo se mira en los primeros bytes del archivo. La extensión puede mentir.
        Format detected = detectFormatByMagicBytes(rawBytes);

        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(rawBytes))) {
            if (iis == null) {
                throw new InvalidImageException("El archivo de imagen está corrupto o malformado.");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new InvalidImageException("El archivo de imagen está corrupto o malformado.");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                // Se mira el tamaño antes de abrir la imagen: un archivo de pocos KB puede ocupar
                // gigas al descomprimirse y tumbar el servidor.
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0
                        || width > MAX_DIMENSION || height > MAX_DIMENSION
                        || ((long) width * height) > MAX_PIXELS) {
                    throw new InvalidImageException(
                            "Dimensiones de imagen no válidas o excesivas (máximo 4096x4096 / 12 MP)."
                    );
                }

                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw new InvalidImageException("El archivo de imagen está corrupto o malformado.");
                }

                // Si puede tener transparencia se guarda como PNG; si no, como JPG, que ocupa menos.
                boolean hasAlpha = (detected == Format.PNG)
                        || (detected == Format.WEBP && decoded.getColorModel().hasAlpha());

                BufferedImage clean = new BufferedImage(
                        width,
                        height,
                        hasAlpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB
                );
                Graphics2D g = clean.createGraphics();
                try {
                    if (!hasAlpha) {
                        g.setColor(Color.WHITE);
                        g.fillRect(0, 0, width, height);
                    }
                    // Aquí está el truco: solo pasan los píxeles.
                    g.drawImage(decoded, 0, 0, null);
                } finally {
                    g.dispose();
                }

                String formatName = hasAlpha ? "png" : "jpg";
                String contentType = hasAlpha ? "image/png" : "image/jpeg";
                var out = new ByteArrayOutputStream();
                if (!ImageIO.write(clean, formatName, out)) {
                    throw new InvalidImageException("No se pudo reconstruir la imagen en un formato seguro.");
                }
                if (out.size() > MAX_BYTES * 2) {
                    throw new InvalidImageException("La imagen reconstruida supera el tamaño máximo permitido.");
                }
                return new SanitizedImage(
                        out.toByteArray(), formatName, contentType, width, height, reducedCopies(clean)
                );
            } catch (InvalidImageException ex) {
                throw ex;
            } catch (IOException | RuntimeException ex) {
                throw new InvalidImageException("El archivo de imagen está corrupto o malformado.");
            } finally {
                reader.dispose();
            }
        } catch (InvalidImageException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw new InvalidImageException("El archivo de imagen está corrupto o malformado.");
        }
    }

    /**
     * La mini es un cuadrado recortado del centro. La media es la foto entera, y no se crea si la
     * original ya es igual de pequeña.
     */
    private static Map<PhotoSize, byte[]> reducedCopies(BufferedImage clean) throws IOException {
        int width = clean.getWidth();
        int height = clean.getHeight();
        Map<PhotoSize, byte[]> copies = new EnumMap<>(PhotoSize.class);

        int side = Math.min(width, height);
        BufferedImage square = clean.getSubimage((width - side) / 2, (height - side) / 2, side, side);
        int miniSide = Math.min(side, PhotoSize.MINI.pixels());
        copies.put(PhotoSize.MINI, encodeJpeg(shrink(square, miniSide, miniSide)));

        int longest = Math.max(width, height);
        int limit = PhotoSize.MEDIA.pixels();
        if (longest > limit) {
            int mediaWidth = Math.max(1, Math.round((float) width * limit / longest));
            int mediaHeight = Math.max(1, Math.round((float) height * limit / longest));
            copies.put(PhotoSize.MEDIA, encodeJpeg(shrink(clean, mediaWidth, mediaHeight)));
        }
        return copies;
    }

    /**
     * Reduce a la mitad tantas veces como haga falta antes del último paso. De un solo salto grande la
     * foto quedaría con bordes dentados. Lo transparente se vuelve blanco, porque JPG no lo admite.
     */
    private static BufferedImage shrink(BufferedImage source, int width, int height) {
        BufferedImage current = source;
        do {
            int nextWidth = Math.max(width, current.getWidth() / 2);
            int nextHeight = Math.max(height, current.getHeight() / 2);
            BufferedImage next = new BufferedImage(nextWidth, nextHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = next.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(current, 0, 0, nextWidth, nextHeight, Color.WHITE, null);
            } finally {
                g.dispose();
            }
            current = next;
        } while (current.getWidth() > width || current.getHeight() > height);
        return current;
    }

    private static byte[] encodeJpeg(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        var out = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(REDUCED_QUALITY);
            writer.setOutput(ios);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    /**
     * Reconoce el formato por su "firma", los primeros bytes que todo PNG, JPEG o WebP debe tener.
     */
    private static Format detectFormatByMagicBytes(byte[] raw) {
        if (isPng(raw)) {
            return Format.PNG;
        }
        if (isJpeg(raw)) {
            return Format.JPEG;
        }
        if (isWebp(raw)) {
            return Format.WEBP;
        }
        throw new InvalidImageException(
                "Formato de archivo no permitido. Solo se aceptan imágenes reales PNG, JPEG o WebP."
        );
    }

    private static boolean isPng(byte[] raw) {
        return raw.length >= 8
                && (raw[0] & 0xFF) == 0x89
                && raw[1] == 0x50
                && raw[2] == 0x4E
                && raw[3] == 0x47
                && raw[4] == 0x0D
                && raw[5] == 0x0A
                && raw[6] == 0x1A
                && raw[7] == 0x0A;
    }

    private static boolean isJpeg(byte[] raw) {
        return raw.length >= 3
                && (raw[0] & 0xFF) == 0xFF
                && (raw[1] & 0xFF) == 0xD8
                && (raw[2] & 0xFF) == 0xFF;
    }

    private static boolean isWebp(byte[] raw) {
        return raw.length >= 16
                && raw[0] == 'R' && raw[1] == 'I' && raw[2] == 'F' && raw[3] == 'F'
                && raw[8] == 'W' && raw[9] == 'E' && raw[10] == 'B' && raw[11] == 'P';
    }
}
