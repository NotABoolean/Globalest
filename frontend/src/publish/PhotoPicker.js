import { Image } from 'expo-image';
import { useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';
import { imageUrl } from '../api';
import { Icon, IconButton, T, Touch } from '../components/ui';
import { pickPhotos, uploadPhoto } from '../photos';
import { colors, radius } from '../theme';
import { useToast } from '../toast';

const MAX_PHOTOS = 10; // el mismo límite que el backend

/**
 * Elegir y subir fotos. "photos" son las direcciones ya subidas; la primera es la portada. Las fotos
 * se suben de una en una: si una falla, las anteriores se conservan.
 */
export default function PhotoPicker({ photos, onChange }) {
  const toast = useToast();
  const [uploading, setUploading] = useState(0); // cuántas faltan por subir

  async function add() {
    let uploaded = photos;
    try {
      const chosen = await pickPhotos(MAX_PHOTOS - photos.length);
      for (let i = 0; i < chosen.length; i++) {
        setUploading(chosen.length - i);
        uploaded = [...uploaded, await uploadPhoto(chosen[i])];
        onChange(uploaded);
      }
    } catch (err) {
      toast(err);
    } finally {
      setUploading(0);
    }
  }

  return (
    <View style={{ gap: 12 }}>
      <View>
        <T variant="strong">Fotos</T>
        <T variant="small" color="soft">
          La primera es la portada. Sin fotos, la portada es el dibujo de tu ruta.
        </T>
      </View>
      <View style={styles.grid}>
        {photos.map((url, i) => (
          <View key={url} style={styles.photo}>
            <Image source={imageUrl(url)} style={StyleSheet.absoluteFill} contentFit="cover" transition={200} alt={`Foto ${i + 1}`} />
            <IconButton
              name="x"
              size={32}
              back={colors.white}
              label={`Quitar la foto ${i + 1}`}
              disabled={uploading > 0}
              onPress={() => onChange(photos.filter((p) => p !== url))}
              style={{ position: 'absolute', top: 6, right: 6 }}
            />
          </View>
        ))}
        {photos.length < MAX_PHOTOS && (
          <Touch onPress={add} disabled={uploading > 0} accessibilityLabel="Añadir fotos" style={[styles.photo, styles.add]}>
            {uploading > 0 ? <ActivityIndicator color={colors.primary} /> : <Icon name="image" size={24} color={colors.primary} />}
            <T variant="small">{uploading > 0 ? `Subiendo ${uploading}…` : 'Añadir fotos'}</T>
          </Touch>
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: 10 },
  photo: { width: 120, height: 96, borderRadius: radius.md, overflow: 'hidden', backgroundColor: colors.mist },
  add: {
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    borderWidth: 2,
    borderStyle: 'dashed',
    borderColor: '#B0B0B0',
  },
});
