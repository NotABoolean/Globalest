import { useEffect, useRef } from 'react';
import { Linking } from 'react-native';
import { WebView } from 'react-native-webview';
import { colors } from '../theme';
import { explorePage, routePage } from './mapPage';

// Origen ficticio interno para el WebView: así las únicas URLs permitidas dentro son nuestra propia
// página y los enlaces de crédito en ALLOWED_EXTERNAL_HOSTS se abren en el navegador del móvil.
const BASE_URL = 'https://globalest.invalid/';
const EXPLORE = { html: explorePage, baseUrl: BASE_URL };
const ROUTE = { html: routePage, baseUrl: BASE_URL };
const ALLOWED_EXTERNAL_HOSTS = new Set([
  'www.openstreetmap.org',
  'openstreetmap.org',
  'openfreemap.org',
  'www.openmaptiles.org',
  'maplibre.org',
  'routing.openstreetmap.de',
]);

function isAllowedExternalUrl(rawUrl) {
  try {
    const parsed = new URL(rawUrl);
    return parsed.protocol === 'https:' && ALLOWED_EXTERNAL_HOSTS.has(parsed.hostname);
  } catch {
    return false;
  }
}

/**
 * El mapa en Android y iPhone: la misma página HTML dentro de un WebView aislado. La app y el mapa
 * solo se hablan mediante mensajes JSON (sendRef y onMessage).
 */
export default function MapFrame({ detailed, onMessage, sendRef }) {
  const view = useRef(null);

  useEffect(() => {
    sendRef.current = (message) =>
      view.current?.injectJavaScript(`window.receive(${JSON.stringify(message)}); true;`);
  }, [sendRef]);

  return (
    <WebView
      ref={view}
      source={detailed ? ROUTE : EXPLORE}
      originWhitelist={['https://globalest.invalid']}
      applicationNameForUserAgent="Globalest/1.0"
      onMessage={(event) => {
        try {
          onMessage(JSON.parse(event.nativeEvent.data));
        } catch {
          // Se ignoran mensajes malformados desde el WebView.
        }
      }}
      // Solo se permite cargar la página base; los enlaces externos HTTPS autorizados se abren fuera.
      onShouldStartLoadWithRequest={({ url }) => {
        if (url === BASE_URL) return true;
        if (isAllowedExternalUrl(url)) {
          Linking.openURL(url).catch(() => {});
        }
        return false;
      }}
      // Las fotos de los pines salen del backend. En desarrollo va por http, y Android las bloquearía
      // dentro de una página https.
      mixedContentMode={__DEV__ ? 'compatibility' : 'never'}
      nestedScrollEnabled
      style={{ flex: 1, backgroundColor: detailed ? colors.mist : colors.sky }}
    />
  );
}
