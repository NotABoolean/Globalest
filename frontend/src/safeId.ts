// Los ids reales son UUID y los de la demo, palabras con guiones. Sin barras, puntos ni "%", un id no
// puede cambiar la ruta a la que se navega ni la dirección que se pide al backend.
const SAFE_ID_PATTERN = /^[\w-]{8,64}$/;

/** El id que llega en un parámetro de la dirección, o null si falta o no tiene forma de id. */
export function safeId(param: string | string[] | undefined): string | null {
  const id = Array.isArray(param) ? param[0] : param;
  return id !== undefined && SAFE_ID_PATTERN.test(id) ? id : null;
}
