/**
 * El cielo que se ve detrás del globo. Se ejecuta DENTRO de la página del mapa.
 *
 * Al girar el globo las estrellas se mueven al revés, como si dieras la vuelta a la Tierra mirándola.
 * Una vuelta entera desplaza el cielo justo lo que mide, así que nunca se nota un salto. Hay dos capas:
 * la de lejos se mueve la mitad, y eso da profundidad.
 *
 * Las constelaciones son de verdad: la Osa Mayor, Casiopea, Orión y la Cruz del Sur, con la forma y el
 * brillo que tienen. El resto de estrellas son inventadas, siempre las mismas.
 *
 * En oscuro es una noche: estrellas blancas. En claro, una carta estelar como las de papel: estrellas negras
 * y cada constelación unida con una línea fina.
 */
export const skyScript: string = `
function startSky(map, box) {
  const canvas = document.getElementById('sky');
  const halo = document.getElementById('halo');
  if (!canvas) return () => {};
  const pen = canvas.getContext('2d');
  const HEIGHT = 1400;
  const NEAR = 1800; // ancho en píxeles de una vuelta completa, en cada capa
  const FAR = 900;

  // Azar con semilla: el cielo es igual cada vez que se abre.
  let seed = 20261226;
  const random = () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };

  const stars = []; // { x, y, r: radio, a: opacidad, w: ancho de su capa }
  function scatter(count, w, faintest, brightest) {
    for (let i = 0; i < count; i++) {
      const x = random() * w;
      // Casi la mitad se junta en una franja ondulada, como la Vía Láctea.
      const band = HEIGHT * (0.5 + 0.2 * Math.sin((x / w) * 2 * Math.PI)) + (random() + random() + random() - 1.5) * 260;
      const y = random() < 0.45 ? band : random() * HEIGHT;
      const shine = random() ** 5; // muchas débiles y muy pocas brillantes
      stars.push({ x, y, r: 0.5 + shine * 0.65, a: faintest + shine * (brightest - faintest), w });
    }
  }
  scatter(380, FAR, 0.28, 0.7);
  scatter(300, NEAR, 0.38, 0.8);

  // Cada estrella: ascensión recta en horas, declinación en grados y magnitud (cuanto menor, más brilla).
  const CONSTELLATIONS = [
    { at: [430, 330], ra: 12.3, dec: 55, lines: [[0, 1, 2, 3, 0], [3, 4, 5, 6]], stars: [[11.06, 61.8, 1.8], [11.03, 56.4, 2.4], [11.9, 53.7, 2.4], [12.26, 57, 3.3], [12.9, 56, 1.8], [13.4, 54.9, 2.2], [13.79, 49.3, 1.9]] },
    { at: [1010, 250], ra: 1.02, dec: 60, lines: [[0, 1, 2, 3, 4]], stars: [[0.15, 59.2, 2.3], [0.68, 56.5, 2.2], [0.95, 60.7, 2.2], [1.43, 60.2, 2.7], [1.91, 63.7, 3.4]] },
    { at: [1500, 640], ra: 5.6, dec: 0, lines: [[0, 2, 3, 4, 5, 0], [3, 1], [5, 6]], stars: [[5.92, 7.4, 0.5], [5.24, -8.2, 0.1], [5.42, 6.3, 1.6], [5.53, -0.3, 2.2], [5.6, -1.2, 1.7], [5.68, -1.9, 1.8], [5.8, -9.7, 2.1]] },
    { at: [820, 1090], ra: 12.5, dec: -60, lines: [[0, 2], [1, 3]], stars: [[12.44, -63.1, 0.8], [12.8, -59.7, 1.3], [12.52, -57.1, 1.6], [12.25, -58.7, 2.8]] },
  ];
  const DEGREE = 13;
  const drawings = []; // los trazos de cada constelación: listas de puntos
  for (const { at, ra, dec, lines, stars: members } of CONSTELLATIONS) {
    const placed = members.map(([h, d, magnitude]) => {
      const shine = (3.6 - magnitude) / 3.5;
      return {
        x: at[0] - (h - ra) * 15 * Math.cos((dec * Math.PI) / 180) * DEGREE, // el este queda a la izquierda
        y: at[1] - (d - dec) * DEGREE,
        r: 1.15 + shine * 1.15,
        a: 0.8 + shine * 0.2,
        w: NEAR,
      };
    });
    stars.push(...placed);
    drawings.push(...lines.map((path) => path.map((i) => placed[i])));
  }

  let ratio = 1;
  function resize() {
    ratio = Math.min(2, window.devicePixelRatio || 1);
    canvas.width = box.clientWidth * ratio;
    canvas.height = box.clientHeight * ratio;
  }

  let hidden = false;
  function draw() {
    const zoom = map.getZoom();
    const covered = zoom > 4.2; // el globo ya ocupa toda la pantalla
    if (covered !== hidden) {
      hidden = covered;
      canvas.style.display = halo.style.display = covered ? 'none' : '';
    }
    if (covered) return;
    const width = box.clientWidth;
    const height = box.clientHeight;
    const { lng, lat } = map.getCenter();
    const grow = 2 ** ((zoom - 1.8) * 0.1); // al acercarse, el cielo se abre un poco
    pen.setTransform(ratio, 0, 0, ratio, 0, 0);
    pen.clearRect(0, 0, width, height);
    const dark = document.documentElement.dataset.theme === 'dark';
    // Dónde cae en pantalla un punto del cielo, y cuánto se mueve su capa.
    const place = (x, y, w) => [
      (((x + (lng / 360) * w) % w) + w) % w,
      (((y - lat * (w / 360)) % HEIGHT) + HEIGHT) % HEIGHT,
    ];
    if (!dark) {
      pen.globalAlpha = 0.2;
      pen.strokeStyle = '#111111';
      pen.lineWidth = 1;
      for (const path of drawings) {
        const [px, py] = place(path[0].x, path[0].y, NEAR);
        for (let qx = px - NEAR; qx < width + NEAR; qx += NEAR) {
          for (let qy = py - HEIGHT; qy < height + HEIGHT; qy += HEIGHT) {
            pen.beginPath();
            for (const { x, y } of path) {
              pen.lineTo(width / 2 + (qx + x - path[0].x - width / 2) * grow, height / 2 + (qy + y - path[0].y - height / 2) * grow);
            }
            pen.stroke();
          }
        }
      }
    }
    pen.fillStyle = dark ? '#FFFFFF' : '#111111';
    for (const star of stars) {
      const { x, y, w } = star;
      let { r, a } = star;
      if (!dark) {
        // Sobre blanco, una estrella débil es un punto gris que parece polvo: esas no se dibujan, y las demás
        // van más negras y algo más grandes.
        if (a < 0.4 && w === FAR) continue;
        a = Math.min(1, a + 0.25);
        r *= 1.15;
      }
      const [px, py] = place(x, y, w);
      pen.globalAlpha = a;
      // En pantallas más anchas que la capa, se repite.
      for (let qx = px - w; qx < width + w; qx += w) {
        for (let qy = py - HEIGHT; qy < height + HEIGHT; qy += HEIGHT) {
          const sx = width / 2 + (qx - width / 2) * grow;
          const sy = height / 2 + (qy - height / 2) * grow;
          if (sx < -3 || sy < -3 || sx > width + 3 || sy > height + 3) continue;
          pen.beginPath();
          pen.arc(sx, sy, r, 0, 6.2832);
          pen.fill();
        }
      }
    }
    // El brillo del borde sigue al globo. Su contorno se ve en perspectiva: depende de lo lejos que está
    // la cámara, que con el ángulo de visión de MapLibre es vez y media la altura del mapa.
    const globe = (512 * 2 ** zoom) / (2 * Math.PI * Math.cos((lat * Math.PI) / 180));
    const camera = height * 1.5;
    const edge = (camera * globe) / Math.sqrt(camera * camera + 2 * camera * globe);
    // Usamos transform: scale en lugar de width/height para evitar layout thrashing en cada frame.
    halo.style.transform = 'translate(-50%, -50%) scale(' + (edge / 100).toFixed(4) + ')';
  }

  resize();
  draw();
  map.on('move', draw);
  // Al cambiar de tema, las estrellas cambian de color.
  new MutationObserver(draw).observe(document.documentElement, { attributeFilter: ['data-theme'] });
  return () => {
    resize();
    draw();
  };
}
`;
