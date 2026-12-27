// En la web, una foto es un "blob": un trozo de memoria del navegador con los datos de la imagen.
export const toFormFile = async (uri: string): Promise<Blob> => (await fetch(uri)).blob();
