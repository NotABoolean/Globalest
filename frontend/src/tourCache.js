/**
 * Memoria de los tours ya descargados. Sirve para dos cosas: la ficha se abre al instante con lo que
 * ya enseñaba la tarjeta, y "Mis reservas" sabe el nombre de cada tour. Se vacía al cerrar.
 */
const tours = new Map();

export function rememberTours(list) {
  for (const tour of list) tours.set(tour.id, tour);
}

export function recallTour(id) {
  return tours.get(id) ?? null;
}
