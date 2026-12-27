import { File } from 'expo-file-system';

// En el móvil, una foto es un archivo del teléfono.
export const toFormFile = async (uri: string): Promise<Blob> => new File(uri);
