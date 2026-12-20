import { ImageManipulator, SaveFormat } from 'expo-image-manipulator';
import * as ImagePicker from 'expo-image-picker';
import { uploadImage } from './api';
import { toFormFile } from './formFile';

const MAX_SIDE = 2000; // píxeles del lado más largo: de sobra para una pantalla

/**
 * Abre la galería y devuelve las fotos elegidas como [{ uri, width, height }]. Si se cancela, una
 * lista vacía. Funciona igual en la web, Android e iPhone.
 */
export async function pickPhotos(limit) {
  const result = await ImagePicker.launchImageLibraryAsync({
    mediaTypes: ['images'],
    allowsMultipleSelection: limit > 1,
    selectionLimit: limit,
  });
  return result.canceled ? [] : result.assets.slice(0, limit);
}

/**
 * Prepara una foto y la sube; devuelve su dirección. Antes de enviarla la reduce y la guarda como
 * JPEG. Así una foto de móvil pesa mucho menos, no supera el límite de 12 megapíxeles del servidor y
 * queda ya girada en la posición correcta.
 */
export async function uploadPhoto({ uri }) {
  const original = await ImageManipulator.manipulate(uri).renderAsync();
  const { width, height } = original;
  let image = original;
  if (Math.max(width, height) > MAX_SIDE) {
    const size = width >= height ? { width: MAX_SIDE } : { height: MAX_SIDE };
    image = await ImageManipulator.manipulate(uri).resize(size).renderAsync();
  }
  const saved = await image.saveAsync({ format: SaveFormat.JPEG, compress: 0.85 });

  const form = new FormData();
  const file = await toFormFile(saved.uri);
  form.append('file', file, 'foto.jpg');
  return (await uploadImage(form)).url;
}
