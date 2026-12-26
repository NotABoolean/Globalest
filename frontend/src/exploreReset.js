// Canal ligero en memoria para pedir desde la barra superior (TopBar) que Explorar
// vuelva a su vista inicial (globo mundial sin filtros ni búsqueda), incluso si ya está activa.
const listeners = new Set();

export function onExploreReset(listener) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function requestExploreReset() {
  for (const listener of listeners) listener();
}
