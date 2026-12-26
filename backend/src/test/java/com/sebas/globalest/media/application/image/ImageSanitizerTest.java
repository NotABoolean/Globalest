package com.sebas.globalest.media.application.image;

import com.sebas.globalest.media.domain.exception.InvalidImageException;
import com.sebas.globalest.media.domain.model.PhotoSize;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageSanitizerTest {

    @Test
    @DisplayName("Debe sanear PNG y JPEG válidos conservando dimensiones y generando bytes decodificables")
    void shouldSanitizeValidPngAndJpeg() throws Exception {
        byte[] pngBytes = createSampleImageBytes("png", 16, 12, BufferedImage.TYPE_INT_ARGB);
        byte[] jpgBytes = createSampleImageBytes("jpg", 20, 10, BufferedImage.TYPE_INT_RGB);

        ImageSanitizer.SanitizedImage cleanPng = ImageSanitizer.sanitize(pngBytes);
        assertThat(cleanPng.extension()).isEqualTo("png");
        assertThat(cleanPng.contentType()).isEqualTo("image/png");
        assertThat(cleanPng.width()).isEqualTo(16);
        assertThat(cleanPng.height()).isEqualTo(12);
        BufferedImage decodedPng = ImageIO.read(new ByteArrayInputStream(cleanPng.bytes()));
        assertThat(decodedPng).isNotNull();
        assertThat(decodedPng.getWidth()).isEqualTo(16);
        assertThat(decodedPng.getHeight()).isEqualTo(12);

        ImageSanitizer.SanitizedImage cleanJpg = ImageSanitizer.sanitize(jpgBytes);
        assertThat(cleanJpg.extension()).isEqualTo("jpg");
        assertThat(cleanJpg.contentType()).isEqualTo("image/jpeg");
        assertThat(cleanJpg.width()).isEqualTo(20);
        assertThat(cleanJpg.height()).isEqualTo(10);
        BufferedImage decodedJpg = ImageIO.read(new ByteArrayInputStream(cleanJpg.bytes()));
        assertThat(decodedJpg).isNotNull();
        assertThat(decodedJpg.getWidth()).isEqualTo(20);
        assertThat(decodedJpg.getHeight()).isEqualTo(10);
    }

    @Test
    @DisplayName("Debe sanear WebP lossless válido mediante TwelveMonkeys y re-codificarlo desde matriz de píxeles")
    void shouldSanitizeValidLosslessWebp() throws Exception {
        byte[] webpBytes = new byte[]{
                'R', 'I', 'F', 'F', 0x1a, 0x00, 0x00, 0x00,
                'W', 'E', 'B', 'P', 'V', 'P', '8', 'L',
                0x0d, 0x00, 0x00, 0x00, 0x2f, 0x00, 0x00, 0x00,
                0x10, 0x07, 0x10, 0x11, 0x11, (byte) 0x88, (byte) 0x88, (byte) 0xfe,
                0x07, 0x00
        };

        ImageSanitizer.SanitizedImage sanitized = ImageSanitizer.sanitize(webpBytes);

        assertThat(sanitized.width()).isEqualTo(1);
        assertThat(sanitized.height()).isEqualTo(1);
        assertThat(sanitized.extension()).isIn("png", "jpg");
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(sanitized.bytes()));
        assertThat(decoded).isNotNull();
        assertThat(decoded.getWidth()).isEqualTo(1);
        assertThat(decoded.getHeight()).isEqualTo(1);
    }

    @Test
    @DisplayName("Debe neutralizar payloads troyanos/políglotas y scripts anexados tras el PNG")
    void shouldStripTrojanAndScriptPayloadsAppendedToPng() throws Exception {
        byte[] validPng = createSampleImageBytes("png", 4, 4, BufferedImage.TYPE_INT_ARGB);
        byte[] trojanTail = "MZ-TROJAN-EXECUTABLE-PAYLOAD-<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8);

        byte[] polyglot = new byte[validPng.length + trojanTail.length];
        System.arraycopy(validPng, 0, polyglot, 0, validPng.length);
        System.arraycopy(trojanTail, 0, polyglot, validPng.length, trojanTail.length);

        ImageSanitizer.SanitizedImage sanitized = ImageSanitizer.sanitize(polyglot);

        assertThat(sanitized.extension()).isEqualTo("png");
        assertThat(sanitized.width()).isEqualTo(4);
        assertThat(sanitized.height()).isEqualTo(4);

        String asciiOutput = new String(sanitized.bytes(), StandardCharsets.ISO_8859_1);
        assertThat(asciiOutput)
                .doesNotContain("MZ-TROJAN")
                .doesNotContain("<script>");

        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(sanitized.bytes()));
        assertThat(decoded).isNotNull();
        assertThat(decoded.getWidth()).isEqualTo(4);
        assertThat(decoded.getHeight()).isEqualTo(4);
    }

    @Test
    @DisplayName("Debe rechazar ejecutables disfrazados, SVG XSS, ZIP/JAR, archivos vacíos y > 5 MB")
    void shouldRejectDisguisedExecutablesSvgZipEmptyAndOversizedFiles() {
        byte[] exeBytes = new byte[]{'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};
        byte[] svgBytes = "<svg xmlns=\"http://www.w3.org/2000/svg\" onload=\"alert(1)\"/>".getBytes(StandardCharsets.UTF_8);
        byte[] zipBytes = new byte[]{'P', 'K', 0x03, 0x04, 0x14, 0x00, 0x00, 0x00};
        byte[] oversized = new byte[ImageSanitizer.MAX_BYTES + 1];

        assertThatThrownBy(() -> ImageSanitizer.sanitize(exeBytes)).isInstanceOf(InvalidImageException.class);
        assertThatThrownBy(() -> ImageSanitizer.sanitize(svgBytes)).isInstanceOf(InvalidImageException.class);
        assertThatThrownBy(() -> ImageSanitizer.sanitize(zipBytes)).isInstanceOf(InvalidImageException.class);
        assertThatThrownBy(() -> ImageSanitizer.sanitize(new byte[0])).isInstanceOf(InvalidImageException.class);
        assertThatThrownBy(() -> ImageSanitizer.sanitize(null)).isInstanceOf(InvalidImageException.class);
        assertThatThrownBy(() -> ImageSanitizer.sanitize(oversized)).isInstanceOf(InvalidImageException.class);
    }

    @Test
    @DisplayName("Debe rechazar bombas de píxeles (IHDR 20000x20000) antes de asignar memoria de imagen")
    void shouldRejectPixelBombBeforeDecoding() {
        byte[] pngBomb = craftPngHeaderWithDimensions(20_000, 20_000);

        assertThatThrownBy(() -> ImageSanitizer.sanitize(pngBomb))
                .isInstanceOf(InvalidImageException.class)
                .hasMessageContaining("Dimensiones");
    }

    @Test
    @DisplayName("Debe crear una mini cuadrada y una media proporcional, sin ampliar nunca")
    void shouldCreateReducedCopiesWithoutUpscaling() throws Exception {
        var big = ImageSanitizer.sanitize(createSampleImageBytes("jpg", 2000, 1000, BufferedImage.TYPE_INT_RGB));
        BufferedImage mini = ImageIO.read(new ByteArrayInputStream(big.reduced().get(PhotoSize.MINI)));
        BufferedImage media = ImageIO.read(new ByteArrayInputStream(big.reduced().get(PhotoSize.MEDIA)));
        assertThat(new int[]{mini.getWidth(), mini.getHeight()}).containsExactly(256, 256);
        assertThat(new int[]{media.getWidth(), media.getHeight()}).containsExactly(1200, 600);
        assertThat(big.reduced().get(PhotoSize.MINI).length).isLessThan(big.reduced().get(PhotoSize.MEDIA).length);

        var small = ImageSanitizer.sanitize(createSampleImageBytes("png", 100, 40, BufferedImage.TYPE_INT_ARGB));
        BufferedImage smallMini = ImageIO.read(new ByteArrayInputStream(small.reduced().get(PhotoSize.MINI)));
        assertThat(new int[]{smallMini.getWidth(), smallMini.getHeight()}).containsExactly(40, 40);
        assertThat(small.reduced()).doesNotContainKey(PhotoSize.MEDIA);
    }

    private static byte[] createSampleImageBytes(String format, int width, int height, int imageType) throws Exception {
        BufferedImage img = new BufferedImage(width, height, imageType);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, width, height);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private static byte[] craftPngHeaderWithDimensions(int width, int height) {
        byte[] sig = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        ByteBuffer ihdrPayload = ByteBuffer.allocate(17);
        ihdrPayload.put(new byte[]{'I', 'H', 'D', 'R'});
        ihdrPayload.putInt(width);
        ihdrPayload.putInt(height);
        ihdrPayload.put((byte) 8);
        ihdrPayload.put((byte) 2);
        ihdrPayload.put((byte) 0);
        ihdrPayload.put((byte) 0);
        ihdrPayload.put((byte) 0);

        CRC32 crc = new CRC32();
        crc.update(ihdrPayload.array());

        ByteBuffer out = ByteBuffer.allocate(sig.length + 4 + ihdrPayload.capacity() + 4);
        out.put(sig);
        out.putInt(13);
        out.put(ihdrPayload.array());
        out.putInt((int) crc.getValue());
        return out.array();
    }
}
