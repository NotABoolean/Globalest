import { useEffect, useRef } from 'react';
import { leafletPage } from './leafletPage';

/**
 * El mapa en la web: un iframe. "sandbox" lo encierra, de modo que el código del mapa no puede leer
 * la sesión ni tocar el resto de la página.
 */
export default function MapFrame({ onMessage, sendRef }) {
  const frame = useRef(null);
  const latest = useRef(onMessage);

  useEffect(() => {
    latest.current = onMessage;
  }, [onMessage]);

  useEffect(() => {
    sendRef.current = (message) =>
      frame.current?.contentWindow?.postMessage(JSON.stringify(message), '*');
    const listen = (event) => {
      // Solo se escucha a este iframe: cualquier otra ventana podría enviar mensajes.
      if (event.source !== frame.current?.contentWindow) return;
      try {
        latest.current(JSON.parse(event.data));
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
      title="Mapa"
      srcDoc={leafletPage}
      sandbox="allow-scripts allow-popups allow-popups-to-escape-sandbox"
      style={{ width: '100%', height: '100%', border: 0, display: 'block' }}
    />
  );
}
