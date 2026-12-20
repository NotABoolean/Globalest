import { useEffect, useRef } from 'react';
import { Linking } from 'react-native';
import { WebView } from 'react-native-webview';
import { colors } from '../theme';
import { leafletPage } from './leafletPage';

// OpenStreetMap pide que cada aplicación se identifique al descargar el mapa.
const BASE_URL = 'https://globalest.invalid/';
const SOURCE = { html: leafletPage, baseUrl: BASE_URL };
const ALLOWED_EXTERNAL_HOSTS = new Set([
  'www.openstreetmap.org',
  'openstreetmap.org',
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

/** El mapa en Android y iPhone: la misma página dentro de un WebView. */
export default function MapFrame({ onMessage, sendRef }) {
  const view = useRef(null);

  useEffect(() => {
    sendRef.current = (message) =>
      view.current?.injectJavaScript(`window.receive(${JSON.stringify(message)}); true;`);
  }, [sendRef]);

  return (
    <WebView
      ref={view}
      source={SOURCE}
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
      nestedScrollEnabled
      style={{ flex: 1, backgroundColor: colors.mist }}
    />
  );
}
