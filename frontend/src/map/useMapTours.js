import { useEffect, useRef, useState } from 'react';
import { getMapTours } from '../api';
import { useToast } from '../toast';
import { rememberPins } from '../tourCache';
import { covers, widen } from './box';

/**
 * Los tours de la zona que se ve. Solo pregunta al backend si lo que ya tiene no sirve: con pocos tours,
 * la primera respuesta trae el mundo entero y no se vuelve a pedir nada.
 *
 * Mientras llega una respuesta se conservan los tours anteriores, para que los pines no parpadeen.
 */
export function useMapTours({ text, category, box }) {
  const toast = useToast();
  const [loaded, setLoaded] = useState(null); // { text, category, asked, box, tours, total }
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const latest = useRef(null);

  const same = loaded?.text === text && loaded?.category === category;
  const ready = same && covers(loaded, box);

  useEffect(() => {
    const had = latest.current;
    if (had?.text === text && had.category === category && covers(had, box)) return undefined;
    let current = true; // si el mapa se mueve antes, esta respuesta se ignora
    const wide = widen(box);
    getMapTours({ box: wide, q: text, category }).then(
      ({ tours, total }) => {
        if (!current) return;
        rememberPins(tours);
        latest.current = { text, category, asked: box, box: wide, tours, total };
        setLoaded(latest.current);
        setFailed(false);
      },
      (err) => {
        if (!current) return;
        setFailed(true);
        toast(err);
      }
    );
    return () => {
      current = false;
    };
  }, [text, category, box, attempt, toast]);

  return {
    tours: loaded?.tours ?? null,
    total: loaded?.total ?? 0,
    loading: !ready && !failed,
    failed: failed && !ready,
    retry: () => {
      setFailed(false);
      setAttempt((n) => n + 1);
    },
  };
}
