import { useEffect, useRef } from 'react';
import { Linking } from 'react-native';
import { WebView } from 'react-native-webview';
import { colors } from '../theme';
import { leafletPage } from './leafletPage';

// OpenStreetMap pide que cada aplicación se identifique al descargar el mapa.
const SOURCE = { html: leafletPage, baseUrl: 'https://globalest.invalid/' };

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
      originWhitelist={['*']}
      applicationNameForUserAgent="Globalest/1.0"
      onMessage={(event) => onMessage(JSON.parse(event.nativeEvent.data))}
      // Los enlaces del mapa se abren en el navegador, no dentro del recuadro.
      onShouldStartLoadWithRequest={({ url, navigationType }) => {
        if (navigationType !== 'click') return true;
        Linking.openURL(url);
        return false;
      }}
      nestedScrollEnabled
      style={{ flex: 1, backgroundColor: colors.mist }}
    />
  );
}
