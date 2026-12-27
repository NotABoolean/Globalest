import { Image } from 'expo-image';
import { useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';
import { imageUrl } from '../api';
import { Icon, IconButton, T, Touch } from '../components/ui';
import { tr } from '../i18n';
import { pickPhotos, uploadPhoto } from '../photos';
import { colors, radius } from '../theme';
import { useToast } from '../toast';

const MAX_PHOTOS = 10; // el mismo límite que el backend

/**
 * Elegir y subir fotos. "photos" son las direcciones ya subidas; la primera es la portada. Las fotos
 * se suben de una en una: si una falla, las anteriores se conservan.
 */
export default function PhotoPicker({
  photos,
  onChange,
}: {
  photos: readonly string[];
  onChange: (photos: string[]) => void;
}) {
  const toast = useToast();
  const [uploading, setUploading] = useState(0); // cuántas faltan por subir

  async function add() {
    let uploaded: string[] = [...photos];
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
        <T variant="strong">{tr('Fotos')}</T>
        <T variant="small" color="soft">
          {tr('La primera es la portada. Sin fotos, la portada es el dibujo de tu ruta.')}
        </T>
      </View>
      <View style={styles.grid}>
        {photos.map((url, i) => (
          <View key={url} style={styles.photo}>
            <Image
              source={imageUrl(url, 'mini')}
              style={StyleSheet.absoluteFill}
              contentFit="cover"
              transition={200}
              alt={tr('Foto {n}', { n: i + 1 })}
            />
            <IconButton
              name="x"
              size={44}
              back={colors.surface}
              label={tr('Quitar la foto {n}', { n: i + 1 })}
              disabled={uploading > 0}
              onPress={() => onChange(photos.filter((p) => p !== url))}
              style={{ position: 'absolute', top: 4, right: 4 }}
            />
            {i > 0 && (
              <Touch
                disabled={uploading > 0}
                accessibilityLabel={tr('Usar la foto {n} como portada', { n: i + 1 })}
                onPress={() => onChange([url, ...photos.filter((p) => p !== url)])}
                containerStyle={{ position: 'absolute', left: 6, bottom: 6 }}
                style={{ paddingHorizontal: 8, paddingVertical: 4, borderRadius: radius.full, backgroundColor: colors.surface }}
              >
                <T variant="small" style={{ fontSize: 12, lineHeight: 16 }}>{tr('Portada')}</T>
              </Touch>
            )}
          </View>
        ))}
        {photos.length < MAX_PHOTOS && (
          <Touch onPress={add} disabled={uploading > 0} accessibilityLabel={tr('Añadir fotos')} style={[styles.photo, styles.add]}>
            {uploading > 0 ? <ActivityIndicator color={colors.primary} /> : <Icon name="image" size={24} color={colors.primary} />}
            <T variant="small">{uploading > 0 ? tr('Subiendo {n}…', { n: uploading }) : tr('Añadir fotos')}</T>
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
    borderColor: colors.control,
  },
});
