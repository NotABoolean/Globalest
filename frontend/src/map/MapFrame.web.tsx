import { useEffect, useRef, useState, type RefObject } from 'react';
import { tr } from '../i18n';
import { useTheme } from '../theme';
import type { BoundingBox } from './box';
import { explorePage, routePage } from './mapPage';

export type MapMovedEvent = {
  type: 'moved';
  level: number;
  box: BoundingBox;
  place: string | null;
  front: { id: string; name: string; count: number; points: [number, number][] } | null;
};

export type MapMessage =
  | { type: 'ready' }
  | { type: 'tour'; id: string }
  | { type: 'stop'; index: number }
  | MapMovedEvent
  | { type: 'addStop'; lat: number; lon: number; index?: number }
  | { type: 'moveStop'; index: number; lat: number; lon: number };

export type MapFrameProps = {
  detailed?: boolean;
  onMessage: (message: MapMessage) => void;
  sendRef: RefObject<(message: Record<string, unknown>) => void>;
};

/**
 * El mapa en la web: un iframe. "sandbox" sin "allow-same-origin" lo encierra en un origen opaco, de
 * modo que el código del mapa no puede leer la sesión, cookies ni almacenamiento de la aplicación.
 * La comunicación ocurre exclusivamente por mensajes JSON.
 */
export default function MapFrame({ detailed, onMessage, sendRef }: MapFrameProps) {
  const frame = useRef<HTMLIFrameElement>(null);
  const theme = useTheme();
  // La página se crea una vez: otro HTML volvería a cargar el mapa. Los cambios de tema llegan por mensaje.
  const [html] = useState(() => (detailed ? routePage : explorePage)(theme));
  const latest = useRef(onMessage);

  useEffect(() => {
    latest.current = onMessage;
  }, [onMessage]);

  useEffect(() => {
    sendRef.current = (message) =>
      frame.current?.contentWindow?.postMessage(JSON.stringify(message), '*');
    const listen = (event: MessageEvent) => {
      // Solo se escucha a este iframe: cualquier otra ventana podría enviar mensajes.
      if (event.source !== frame.current?.contentWindow || typeof event.data !== 'string') return;
      try {
        latest.current(JSON.parse(event.data) as MapMessage);
      } catch {
        // Se ignoran mensajes malformados desde el iframe.
      }
    };
    window.addEventListener('message', listen);
    return () => window.removeEventListener('message', listen);
  }, [sendRef]);

  return (
    <iframe
      ref={frame}
      title={tr('Mapa')}
      srcDoc={html}
      sandbox="allow-scripts allow-popups allow-popups-to-escape-sandbox"
      style={{ width: '100%', height: '100%', border: 0, display: 'block' }}
    />
  );
}
