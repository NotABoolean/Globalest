import { Link, usePathname } from 'expo-router';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useSession } from '../session';
import { colors, fonts, MAX_WIDTH, radius } from '../theme';
import Logo from './Logo';
import { Icon } from './ui';

export const TABS = [
  { href: '/', label: 'Explorar', icon: 'compass' },
  { href: '/reservas', label: 'Reservas', icon: 'bookmark' },
  { href: '/publicar', label: 'Publicar', icon: 'plus-circle' },
  { href: '/cuenta', label: 'Cuenta', icon: 'user' },
];

/** Si ya has entrado, la pestaña "Cuenta" lleva tu nombre. */
function useTabs() {
  const { user } = useSession();
  const path = usePathname();
  return TABS.map((tab) => ({
    ...tab,
    active: path === tab.href,
    label: tab.href === '/cuenta' ? (user ? user.firstName : 'Entrar') : tab.label,
  }));
}

/** Menú superior del ordenador. */
export function TopBar() {
  const tabs = useTabs();
  const insets = useSafeAreaInsets();
  return (
    <View style={[styles.top, { paddingTop: insets.top }]} role="navigation">
      <View style={styles.topInner}>
        <Link href="/" asChild>
          <Pressable accessibilityLabel="Globalest, ir a Explorar">
            <Logo />
          </Pressable>
        </Link>
        <View style={styles.topLinks}>
          {tabs.map((tab) => (
            <Link key={tab.href} href={tab.href} asChild>
              <Pressable aria-current={tab.active ? 'page' : undefined} accessibilityLabel={tab.label} style={styles.topLink}>
                {tab.href === '/cuenta' && <Icon name="user" size={18} />}
                <Text style={[styles.topText, tab.active && { color: colors.ink }]} numberOfLines={1}>
                  {tab.label}
                </Text>
                {tab.active && <View style={styles.underline} />}
              </Pressable>
            </Link>
          ))}
        </View>
      </View>
    </View>
  );
}

/** Menú inferior del móvil, al alcance del pulgar. */
export function BottomBar() {
  const tabs = useTabs();
  const insets = useSafeAreaInsets();
  return (
    <View style={[styles.bottom, { paddingBottom: insets.bottom + 6 }]} role="navigation">
      {tabs.map((tab) => (
        <Link key={tab.href} href={tab.href} asChild>
          <Pressable aria-current={tab.active ? 'page' : undefined} accessibilityLabel={tab.label} style={styles.bottomLink}>
            <View style={styles.bottomIcon}>
              {tab.active && <View style={styles.pill} />}
              <Icon name={tab.icon} size={21} color={tab.active ? colors.sea : colors.soft} />
            </View>
            <Text style={[styles.bottomText, tab.active && { color: colors.sea }]} numberOfLines={1}>
              {tab.label}
            </Text>
          </Pressable>
        </Link>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  top: { backgroundColor: colors.white, borderBottomWidth: 1, borderBottomColor: colors.line, zIndex: 10 },
  topInner: {
    width: '100%',
    maxWidth: MAX_WIDTH + 64,
    alignSelf: 'center',
    height: 68,
    paddingHorizontal: 32,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  topLinks: { flexDirection: 'row', gap: 32, height: 68 },
  topLink: { flexDirection: 'row', alignItems: 'center', gap: 8, height: 68 },
  topText: { fontFamily: fonts.bold, fontSize: 16, color: colors.soft, maxWidth: 160 },
  underline: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: 0,
    height: 3,
    borderRadius: 2,
    backgroundColor: colors.route,
  },
  bottom: {
    flexDirection: 'row',
    paddingTop: 8,
    backgroundColor: colors.white,
    borderTopWidth: 1,
    borderTopColor: colors.line,
  },
  bottomLink: { flex: 1, alignItems: 'center', gap: 2 },
  bottomIcon: { paddingHorizontal: 18, paddingVertical: 4 },
  pill: {
    position: 'absolute',
    top: 0,
    left: 0,
    right: 0,
    bottom: 0,
    borderRadius: radius.full,
    backgroundColor: colors.seaTint,
  },
  bottomText: { fontFamily: fonts.medium, fontSize: 13, color: colors.soft, maxWidth: 88 },
});
