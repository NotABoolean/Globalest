import { ImageManipulator, SaveFormat } from 'expo-image-manipulator';
import * as ImagePicker from 'expo-image-picker';
import { uploadImage, uploadMyPhoto, type User } from './api';
import { toFormFile } from './formFile';

const MAX_SIDE = 2000; // píxeles del lado más largo: de sobra para una pantalla
const PROFILE_SIDE = 512; // la de perfil se ve siempre pequeña

/**
 * Abre la galería y devuelve las fotos elegidas como [{ uri, width, height }]. Si se cancela, una
 * lista vacía. Funciona igual en la web, Android e iPhone.
 */
export async function pickPhotos(limit: number): Promise<ImagePicker.ImagePickerAsset[]> {
  const result = await ImagePicker.launchImageLibraryAsync({
    mediaTypes: ['images'],
    allowsMultipleSelection: limit > 1,
    selectionLimit: limit,
  });
  return result.canceled ? [] : result.assets.slice(0, limit);
}

/** Elegir la foto de perfil. En el móvil deja recortarla en cuadrado; en la web se usa el centro. */
export async function pickProfilePhoto(): Promise<ImagePicker.ImagePickerAsset | null> {
  const result = await ImagePicker.launchImageLibraryAsync({
    mediaTypes: ['images'],
    allowsEditing: true,
    aspect: [1, 1],
  });
  return result.canceled ? null : result.assets[0];
}

/** Sube una foto para un tour y devuelve su dirección. */
export const uploadPhoto = async ({ uri }: { uri: string }): Promise<string> =>
  (await uploadImage(await toForm(uri, MAX_SIDE))).url;

/** Sube la foto de perfil y devuelve el usuario ya actualizado. */
export const uploadProfilePhoto = async ({ uri }: { uri: string }): Promise<User> =>
  uploadMyPhoto(await toForm(uri, PROFILE_SIDE));

/**
 * Prepara una foto para enviarla: la reduce y la guarda como JPEG. Así una foto de móvil pesa mucho menos,
 * no supera el límite de 12 megapíxeles del servidor y queda ya girada en la posición correcta.
 */
async function toForm(uri: string, maxSide: number): Promise<FormData> {
  const original = await ImageManipulator.manipulate(uri).renderAsync();
  const { width, height } = original;
  let image = original;
  if (Math.max(width, height) > maxSide) {
    const size = width >= height ? { width: maxSide } : { height: maxSide };
    image = await ImageManipulator.manipulate(uri).resize(size).renderAsync();
  }
  const saved = await image.saveAsync({ format: SaveFormat.JPEG, compress: 0.85 });

  const form = new FormData();
  const file = await toFormFile(saved.uri);
  form.append('file', file, 'foto.jpg');
  return form;
}
