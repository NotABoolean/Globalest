# Prototipo: del globo al mapa

Abre `index.html` en el navegador (hace falta internet). No es código de la app: sirve para decidir.

**Idea:** el zoom decide cuánto se enseña y cuánto se puede buscar.

| Escala | Pines | Búsqueda | Se descarga |
|---|---|---|---|
| Mundo | Lugares | Lugares y tours de todo el mundo | Nada de mapa |
| País | Lugares | Lo que se ve | Mapa y miniaturas visibles |
| Ciudad | Principales con foto, resto en punto | Se suman las categorías | Igual |
| Barrio | Todos, con precio | Se suman Hoy, Gratis y Menos de 2 h | Igual |

## Cómo se evita el peso
- El globo se dibuja con 916 puntos propios.
- Ir a otra ciudad no descarga las escalas intermedias: el globo se acerca, funde y aparece en destino.
- No se pide el nivel 14 del mapa (hasta 600 KB por trozo). A cambio, se pierden nombres de algunos barrios.
- Pin y lista usan la misma miniatura de 176 px. La foto grande solo se pide al abrir el tour.
- Con el mapa en movimiento solo se repinta al cambiar de escala o al parar.

## Para verlo en un estado concreto
`index.html?tema=oscuro&lugar=Madrid&zoom=14.4&tour=1`

Tours, precios y horarios son inventados. Fotos: [créditos](fotos/CREDITOS.md). Mapa: OpenFreeMap, © OpenMapTiles, datos de OpenStreetMap. Librería: MapLibre GL JS 5.24.2.
