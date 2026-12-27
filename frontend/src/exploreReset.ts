// Canal ligero en memoria para pedir desde la barra superior (TopBar) que Explorar
// vuelva a su vista inicial (globo mundial sin filtros ni búsqueda), incluso si ya está activa.
const listeners = new Set<() => void>();

export function onExploreReset(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function requestExploreReset(): void {
  for (const listener of listeners) listener();
}
