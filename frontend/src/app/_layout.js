import { PlusJakartaSans_400Regular } from '@expo-google-fonts/plus-jakarta-sans/400Regular';
import { PlusJakartaSans_500Medium } from '@expo-google-fonts/plus-jakarta-sans/500Medium';
import { PlusJakartaSans_600SemiBold } from '@expo-google-fonts/plus-jakarta-sans/600SemiBold';
import { PlusJakartaSans_700Bold } from '@expo-google-fonts/plus-jakarta-sans/700Bold';
import { useFonts } from 'expo-font';
import { router, Stack } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import * as SystemUI from 'expo-system-ui';
import { useEffect } from 'react';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { cameFromSettings } from '../restart';
import { SessionProvider } from '../session';
import { colors, isDark } from '../theme';
import { ToastProvider } from '../toast';

// La pantalla de arranque (app.json) espera a que haya letra: si se quitara antes, se vería un hueco vacío.
SplashScreen.preventAutoHideAsync();
// Lo que hay detrás de las pantallas. Se ve al girar el móvil o al abrir el teclado, y por defecto es blanco.
SystemUI.setBackgroundColorAsync(colors.page);

/**
 * El marco de toda la aplicación. En src/app cada archivo es una pantalla y su nombre es su dirección:
 * reservas.js es /reservas y tour/[id].js es /tour/<id del tour>.
 */
export default function RootLayout() {
  const [fontsLoaded, fontsFailed] = useFonts({
    PlusJakartaSans_400Regular,
    PlusJakartaSans_500Medium,
    PlusJakartaSans_600SemiBold,
    PlusJakartaSans_700Bold,
  });
  // Si la letra no se puede descargar, se sigue con la del sistema.
  const ready = fontsLoaded || Boolean(fontsFailed);
  useEffect(() => {
    if (!ready) return;
    if (cameFromSettings()) router.push('/ajustes');
    SplashScreen.hide();
  }, [ready]);
  if (!ready) return null;

  return (
    <SafeAreaProvider>
      <SessionProvider>
        <ToastProvider>
          <StatusBar style={isDark ? 'light' : 'dark'} />
          <Stack
            screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.page } }}
          />
        </ToastProvider>
      </SessionProvider>
    </SafeAreaProvider>
  );
}
