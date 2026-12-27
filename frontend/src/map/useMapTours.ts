import { useEffect, useRef, useState } from 'react';
import { getMapTours, type TourPin } from '../api';
import { useToast } from '../toast';
import { onToursChange, rememberPins } from '../tourCache';
import { covers, widen, type BoundingBox } from './box';

type LoadedTours = {
  text: string;
  category: string;
  asked: BoundingBox;
  box: BoundingBox;
  tours: TourPin[];
  total: number;
};

/**
 * Los tours de la zona que se ve. Solo pregunta al backend si lo que ya tiene no sirve: con pocos tours,
 * la primera respuesta trae el mundo entero y no se vuelve a pedir nada.
 *
 * Mientras llega una respuesta se conservan los tours anteriores, para que los pines no parpadeen.
 */
export function useMapTours({ text, category, box }: { text: string; category: string; box: BoundingBox }) {
  const toast = useToast();
  const [loaded, setLoaded] = useState<LoadedTours | null>(null);
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const latest = useRef<LoadedTours | null>(null);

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
      (err: unknown) => {
        if (!current) return;
        setFailed(true);
        toast(err instanceof Error ? err : String(err));
      },
    );
    return () => {
      current = false;
    };
  }, [text, category, box, attempt, toast]);

  useEffect(
    () =>
      onToursChange(() => {
        latest.current = null; // lo descargado ya no vale: hay que preguntar otra vez
        setAttempt((n) => n + 1);
      }),
    [],
  );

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
