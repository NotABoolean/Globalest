import * as Linking from 'expo-linking';
import { Platform, StyleSheet, View } from 'react-native';
import Logo from '../components/Logo';
import SubPage from '../components/SubPage';
import { Icon, T, Touch } from '../components/ui';
import { tr } from '../i18n';
import SeoHead from '../seo/SeoHead';
import { colors } from '../theme';
import { VERSION } from '../version';

const platform = (): string =>
  (
    {
      web: tr('Navegador web'),
      android: `Android ${Platform.Version}`,
      ios: `iOS ${Platform.Version}`,
    } as Partial<Record<typeof Platform.OS, string>>
  )[Platform.OS] ?? Platform.OS;

// Lo que usa la aplicación y pide que se le cite. Son nombres propios y licencias: no se traducen.
const credits = () => [
  { name: 'OpenStreetMap', use: tr('Datos del mapa y búsqueda de lugares'), license: 'ODbL', url: 'https://www.openstreetmap.org/copyright' },
  { name: 'OpenFreeMap', use: tr('Las imágenes del mapa'), license: 'MIT', url: 'https://openfreemap.org' },
  { name: 'OpenMapTiles', use: tr('El formato del mapa'), license: 'BSD / CC-BY', url: 'https://www.openmaptiles.org' },
  { name: 'MapLibre', use: tr('Dibuja el globo y el mapa'), license: 'BSD-3', url: 'https://maplibre.org' },
  { name: 'OSRM / FOSSGIS', use: tr('Los caminos a pie de cada ruta'), license: 'BSD-2', url: 'https://routing.openstreetmap.de/about.html' },
  { name: 'Natural Earth', use: tr('Las costas del globo'), license: tr('Dominio público'), url: 'https://www.naturalearthdata.com' },
  { name: 'Plus Jakarta Sans', use: tr('La letra'), license: 'OFL', url: 'https://fonts.google.com/specimen/Plus+Jakarta+Sans' },
  { name: 'Feather', use: tr('Los iconos'), license: 'MIT', url: 'https://feathericons.com' },
];

/** Qué es esto, qué versión es y a quién hay que agradecérselo. */
export default function About() {
  return (
    <SubPage title={tr('Sobre Globalest')} parent="/ajustes">
      <SeoHead title={tr('Sobre Globalest')} />
      <View style={{ gap: 14 }}>
        <Logo />
        <T>{tr('Tours locales, contados sobre un globo que se convierte en mapa.')}</T>
      </View>
      <View>
        <Fact name={tr('Versión')} value={VERSION} />
        <Fact name={tr('Dispositivo')} value={platform()} />
      </View>
      <View style={{ gap: 4 }}>
        <T variant="heading">{tr('Hecho con')}</T>
        {credits().map(({ name, use, license, url }) => (
          <Touch
            key={name}
            role="link"
            scale={0.99}
            accessibilityLabel={`${name}. ${use}`}
            onPress={() => Linking.openURL(url)}
            style={styles.row}
          >
            <View style={{ flex: 1, minWidth: 0 }}>
              <T variant="strong">{name}</T>
              <T variant="small" color="soft">{use}</T>
            </View>
            <T variant="small" color="soft">{license}</T>
            <Icon name="external-link" size={16} color={colors.soft} />
          </Touch>
        ))}
      </View>
    </SubPage>
  );
}

function Fact({ name, value }: { name: string; value: string }) {
  return (
    <View style={styles.row}>
      <T variant="strong" style={{ flex: 1 }}>{name}</T>
      <T color="soft">{value}</T>
    </View>
  );
}

const styles = StyleSheet.create({
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 14,
    minHeight: 54,
    paddingVertical: 10,
    borderBottomWidth: 1,
    borderBottomColor: colors.line,
  },
});
