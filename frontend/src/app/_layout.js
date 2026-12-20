import { Barlow_400Regular } from '@expo-google-fonts/barlow/400Regular';
import { Barlow_500Medium } from '@expo-google-fonts/barlow/500Medium';
import { Barlow_600SemiBold } from '@expo-google-fonts/barlow/600SemiBold';
import { BarlowSemiCondensed_700Bold } from '@expo-google-fonts/barlow-semi-condensed/700Bold';
import { useFonts } from 'expo-font';
import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { SessionProvider } from '../session';
import { colors } from '../theme';
import { ToastProvider } from '../toast';

/**
 * El marco de toda la aplicación. En src/app cada archivo es una pantalla y su nombre es su dirección:
 * reservas.js es /reservas y tour/[id].js es /tour/<id del tour>.
 */
export default function RootLayout() {
  const [fontsLoaded, fontsFailed] = useFonts({
    Barlow_400Regular,
    Barlow_500Medium,
    Barlow_600SemiBold,
    BarlowSemiCondensed_700Bold,
  });
  // Si la letra no se puede descargar, se sigue con la del sistema.
  if (!fontsLoaded && !fontsFailed) return null;

  return (
    <SafeAreaProvider>
      <SessionProvider>
        <ToastProvider>
          <StatusBar style="dark" />
          <Stack
            screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.white } }}
          />
        </ToastProvider>
      </SessionProvider>
    </SafeAreaProvider>
  );
}
