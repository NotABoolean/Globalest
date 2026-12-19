import React, { useRef, useState } from 'react';
import { Image, Platform, Pressable, StyleSheet, Text, View } from 'react-native';
import { uploadTourImage } from './api';

/**
 * Recuadro para subir fotos arrastrándolas o eligiéndolas. Las envía al backend y avisa al formulario
 * con las direcciones resultantes (onChangeUrls). Solo funciona en el navegador; en el móvil muestra
 * un aviso.
 */
export default function ImageDropBox({ token, imageUrls = [], onChangeUrls, onError, onInfo }) {
  const inputRef = useRef(null);
  const [isDragging, setIsDragging] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [metaByUrl, setMetaByUrl] = useState({});

  /**
   * Sube las fotos una a una. Si una falla se detiene y muestra el error; las que ya se habían subido
   * en esa tanda no se añaden al formulario.
   */
  async function processFiles(fileList) {
    const files = Array.from(fileList || []);
    if (files.length === 0) return;

    if (!token) {
      onError?.({
        status: 401,
        code: 'UNAUTHORIZED',
        detail: 'Inicia sesión en la pestaña Cuenta para subir imágenes.',
        violations: [],
      });
      return;
    }

    setUploading(true);
    try {
      const addedUrls = [];
      const nextMeta = {};
      for (const file of files) {
        const uploaded = await uploadTourImage(file, token);
        addedUrls.push(uploaded.url);
        nextMeta[uploaded.url] = {
          width: uploaded.width,
          height: uploaded.height,
        };
      }
      setMetaByUrl((prev) => ({ ...prev, ...nextMeta }));
      onChangeUrls?.([...imageUrls, ...addedUrls]);
      onInfo?.(
        addedUrls.length === 1
          ? 'Imagen sanitizada y subida correctamente.'
          : `${addedUrls.length} imágenes sanitizadas y subidas correctamente.`
      );
    } catch (err) {
      onError?.(err);
    } finally {
      setUploading(false);
    }
  }

  function handleRemove(urlToRemove) {
    onChangeUrls?.(imageUrls.filter((url) => url !== urlToRemove));
  }

  if (Platform.OS !== 'web') {
    return (
      <View style={styles.nativeFallback}>
        <Text style={styles.nativeText}>
          Arrastrar y soltar archivos locales disponible en navegador Web.
        </Text>
      </View>
    );
  }

  return (
    <View style={styles.wrapper}>
      {React.createElement(
        'div',
        {
          onDragEnter: (e) => {
            e.preventDefault();
            e.stopPropagation();
            setIsDragging(true);
          },
          onDragOver: (e) => {
            e.preventDefault();
            e.stopPropagation();
            setIsDragging(true);
          },
          onDragLeave: (e) => {
            e.preventDefault();
            e.stopPropagation();
            setIsDragging(false);
          },
          onDrop: (e) => {
            e.preventDefault();
            e.stopPropagation();
            setIsDragging(false);
            processFiles(e.dataTransfer?.files);
          },
          onClick: () => inputRef.current?.click(),
          style: {
            border: isDragging ? '2px dashed #2563eb' : '2px dashed #94a3b8',
            backgroundColor: isDragging ? '#eff6ff' : '#ffffff',
            borderRadius: 10,
            padding: 16,
            textAlign: 'center',
            cursor: 'pointer',
            transition: 'background-color 120ms ease, border-color 120ms ease',
          },
        },
        React.createElement('input', {
          ref: inputRef,
          type: 'file',
          accept: 'image/png,image/jpeg,image/webp',
          multiple: true,
          style: { display: 'none' },
          onChange: (e) => {
            processFiles(e.target.files);
            // Se vacía para poder elegir otra vez el mismo archivo.
            e.target.value = '';
          },
        }),
        React.createElement(
          'div',
          { style: { fontSize: 13, fontWeight: 600, color: '#0f172a' } },
          uploading
            ? 'Sanitizando y subiendo imágenes...'
            : 'Arrastra aquí imágenes locales (PNG, JPEG o WebP · máx. 5 MB) o haz clic para seleccionar'
        ),
        React.createElement(
          'div',
          { style: { fontSize: 11, color: '#64748b', marginTop: 4 } },
          'Se sanitizan y recodifican en el servidor contra troyanos y metadatos ocultos'
        )
      )}

      {imageUrls.length > 0 && (
        <View style={styles.thumbGrid}>
          {imageUrls.map((url, idx) => {
            const meta = metaByUrl[url];
            return (
              <View key={`${url}-${idx}`} style={styles.thumbCard}>
                <Image source={{ uri: url }} style={styles.thumbImage} />
                {meta && (
                  <Text style={styles.dimText}>
                    {meta.width} x {meta.height}
                  </Text>
                )}
                <Pressable style={styles.removeBtn} onPress={() => handleRemove(url)}>
                  <Text style={styles.removeBtnText}>Quitar</Text>
                </Pressable>
              </View>
            );
          })}
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  wrapper: {
    gap: 8,
  },
  nativeFallback: {
    padding: 10,
    borderRadius: 8,
    borderWidth: 1,
    borderStyle: 'dashed',
    borderColor: '#94a3b8',
    backgroundColor: '#ffffff',
  },
  nativeText: {
    fontSize: 12,
    color: '#64748b',
  },
  thumbGrid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 8,
  },
  thumbCard: {
    width: 116,
    backgroundColor: '#ffffff',
    borderWidth: 1,
    borderColor: '#cbd5e1',
    borderRadius: 8,
    padding: 6,
    alignItems: 'center',
    gap: 4,
  },
  thumbImage: {
    width: 102,
    height: 72,
    borderRadius: 6,
    backgroundColor: '#e2e8f0',
  },
  dimText: {
    fontSize: 11,
    color: '#475569',
    fontWeight: '600',
  },
  removeBtn: {
    backgroundColor: '#fee2e2',
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 6,
  },
  removeBtnText: {
    fontSize: 11,
    fontWeight: '600',
    color: '#991b1b',
  },
});
