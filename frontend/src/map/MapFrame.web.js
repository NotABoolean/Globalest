import { useEffect, useRef } from 'react';
import { tr } from '../i18n';
import { explorePage, routePage } from './mapPage';

/**
 * El mapa en la web: un iframe. "sandbox" sin "allow-same-origin" lo encierra en un origen opaco, de
 * modo que el código del mapa no puede leer la sesión, cookies ni almacenamiento de la aplicación.
 * La comunicación ocurre exclusivamente por mensajes JSON.
 */
export default function MapFrame({ detailed, onMessage, sendRef }) {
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
      title={tr('Mapa')}
      srcDoc={detailed ? routePage : explorePage}
      sandbox="allow-scripts allow-popups allow-popups-to-escape-sandbox"
      style={{ width: '100%', height: '100%', border: 0, display: 'block' }}
    />
  );
}
