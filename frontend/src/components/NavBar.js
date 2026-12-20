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

/**
 * Menú superior del ordenador: logo a la izquierda, secciones en el centro y la cuenta a la derecha,
 * en una píldora. En Explorar se funde con la franja gris del buscador.
 */
export function TopBar() {
  const tabs = useTabs();
  const insets = useSafeAreaInsets();
  const onExplore = usePathname() === '/';
  const account = tabs.at(-1);
  return (
    <View
      style={[styles.top, { paddingTop: insets.top }, onExplore && styles.topBlend]}
      role="navigation"
    >
      <View style={styles.topInner}>
        <View style={styles.topSide}>
          <Link href="/" asChild>
            <Pressable accessibilityLabel="Globalest, ir a Explorar">
              <Logo />
            </Pressable>
          </Link>
        </View>
        <View style={styles.topLinks}>
          {tabs.slice(0, -1).map((tab) => (
            <Link key={tab.href} href={tab.href} asChild>
              <Pressable aria-current={tab.active ? 'page' : undefined} accessibilityLabel={tab.label} style={styles.topLink}>
                {({ hovered }) => (
                  <>
                    <Text style={[styles.topText, (tab.active || hovered) && { color: colors.ink }]} numberOfLines={1}>
                      {tab.label}
                    </Text>
                    <View style={[styles.underline, tab.active ? styles.underlineOn : hovered && styles.underlineHover]} />
                  </>
                )}
              </Pressable>
            </Link>
          ))}
        </View>
        <View style={[styles.topSide, { alignItems: 'flex-end' }]}>
          <Link href={account.href} asChild>
            <Pressable aria-current={account.active ? 'page' : undefined} accessibilityLabel={account.label}>
              {/* El estilo va dentro: "Link asChild" no pasa un estilo que sea función. */}
              {({ hovered }) => (
                <View style={[styles.account, (hovered || account.active) && styles.accountOn]}>
                  <Icon name="menu" size={17} />
                  <Text style={styles.accountText} numberOfLines={1}>{account.label}</Text>
                  <View style={styles.avatar}>
                    <Icon name="user" size={16} color={colors.white} />
                  </View>
                </View>
              )}
            </Pressable>
          </Link>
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
              <Icon name={tab.icon} size={22} color={tab.active ? colors.route : colors.soft} />
            </View>
            <Text style={[styles.bottomText, tab.active && styles.bottomTextOn]} numberOfLines={1}>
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
  topBlend: { backgroundColor: colors.mist, borderBottomWidth: 0 },
  topInner: {
    width: '100%',
    maxWidth: MAX_WIDTH + 64,
    alignSelf: 'center',
    height: 76,
    paddingHorizontal: 32,
    flexDirection: 'row',
    alignItems: 'center',
  },
  topSide: { flex: 1, minWidth: 0 },
  topLinks: { flexDirection: 'row', gap: 28, height: 76 },
  topLink: { justifyContent: 'center', height: 76 },
  topText: { fontFamily: fonts.bold, fontSize: 15, color: colors.soft },
  underline: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: 18,
    height: 2,
    borderRadius: 1,
  },
  underlineOn: { backgroundColor: colors.ink },
  underlineHover: { backgroundColor: colors.line },
  account: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    height: 44,
    paddingLeft: 14,
    paddingRight: 6,
    borderRadius: radius.full,
    borderWidth: 1,
    borderColor: colors.line,
    backgroundColor: colors.white,
    maxWidth: 220,
  },
  accountOn: { boxShadow: '0 2px 8px rgba(0, 0, 0, 0.12)' },
  avatar: {
    width: 30,
    height: 30,
    borderRadius: 15,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: '#717171',
  },
  accountText: { fontFamily: fonts.bold, fontSize: 14, color: colors.ink, flexShrink: 1 },
  bottom: {
    flexDirection: 'row',
    paddingTop: 8,
    backgroundColor: colors.white,
    borderTopWidth: 1,
    borderTopColor: colors.line,
  },
  bottomLink: { flex: 1, alignItems: 'center', gap: 2 },
  bottomIcon: { paddingHorizontal: 18, paddingVertical: 4 },
  bottomText: { fontFamily: fonts.medium, fontSize: 12, color: colors.soft, maxWidth: 88 },
  bottomTextOn: { fontFamily: fonts.bold, color: colors.routeDark },
});
