import { Link, usePathname } from 'expo-router';
import { useState } from 'react';
import { Modal, Pressable, ScrollView, StyleSheet, Text, useWindowDimensions, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { requestExploreReset } from '../exploreReset';
import { tr } from '../i18n';
import { useSession } from '../session';
import { colors, fonts, MAX_WIDTH, radius, shadow } from '../theme';
import Avatar from './Avatar';
import Logo from './Logo';
import Settings from './Settings';
import { Icon, type IconName } from './ui';

const BAR_HEIGHT = 76;
const BAR_WIDTH = MAX_WIDTH + 64;

type TabHref = '/' | '/reservas' | '/publicar' | '/cuenta';
type TabItem = { href: TabHref; label: string; icon: IconName };

export const tabList = (): TabItem[] => [
  { href: '/', label: tr('Explorar'), icon: 'compass' },
  { href: '/reservas', label: tr('Reservas'), icon: 'bookmark' },
  { href: '/publicar', label: tr('Publicar'), icon: 'plus-circle' },
  { href: '/cuenta', label: tr('Cuenta'), icon: 'user' },
];

/** Si ya has entrado, la pestaña "Cuenta" lleva tu nombre. */
function useTabs() {
  const { user } = useSession();
  const path = usePathname();
  return tabList().map((tab) => ({
    ...tab,
    active: path === tab.href,
    label: tab.href === '/cuenta' ? (user ? user.firstName : tr('Entrar')) : tab.label,
  }));
}

/**
 * El menú de la cuenta: se abre debajo de su botón, con todos los ajustes. Va en un Modal para que se cierre
 * al pulsar fuera, incluso encima del mapa, que es otra página y se queda con los clics.
 */
function AccountMenu({ visible, onClose }: { visible: boolean; onClose: () => void }) {
  const { width } = useWindowDimensions();
  const insets = useSafeAreaInsets();
  const right = Math.max(0, (width - BAR_WIDTH) / 2) + 32;
  return (
    <Modal visible={visible} transparent animationType="fade" onRequestClose={onClose}>
      <Pressable style={StyleSheet.absoluteFill} onPress={onClose} accessibilityLabel={tr('Cerrar')} />
      <View
        role="dialog"
        aria-modal={true}
        aria-label={tr('Ajustes')}
        style={[styles.menu, { top: insets.top + BAR_HEIGHT - 8, right }]}
      >
        <ScrollView contentContainerStyle={{ padding: 20 }}>
          <Settings onLeave={onClose} />
        </ScrollView>
      </View>
    </Modal>
  );
}

/**
 * Menú superior del ordenador: logo a la izquierda, secciones en el centro y, a la derecha, el botón que abre
 * la cuenta y los ajustes.
 */
export function TopBar() {
  const tabs = useTabs();
  const insets = useSafeAreaInsets();
  const { user } = useSession();
  const [open, setOpen] = useState(false);
  const account = tabs[tabs.length - 1];
  return (
    <View style={[styles.top, { paddingTop: insets.top }]} role="navigation">
      <View style={styles.topInner}>
        <View style={styles.topSide}>
          <Link href="/" asChild onPress={requestExploreReset}>
            <Pressable accessibilityLabel={tr('Globalest, volver a la vista inicial')}>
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
          <Pressable
            role="button"
            aria-haspopup="dialog"
            aria-expanded={open}
            accessibilityLabel={`${account.label}. ${tr('Cuenta y ajustes')}`}
            onPress={() => setOpen(true)}
          >
            {({ hovered }) => (
              <View style={[styles.account, (hovered || open || account.active) && styles.accountOn]}>
                <Icon name="menu" size={17} />
                <Text style={styles.accountText} numberOfLines={1}>{account.label}</Text>
                {user ? (
                  <Avatar name={user.firstName} photo={user.photo} size={30} />
                ) : (
                  <View style={styles.avatar}>
                    <Icon name="user" size={16} color={colors.white} />
                  </View>
                )}
              </View>
            )}
          </Pressable>
          <AccountMenu visible={open} onClose={() => setOpen(false)} />
        </View>
      </View>
    </View>
  );
}

/** Menú inferior del móvil, al alcance del pulgar. */
export function BottomBar() {
  const tabs = useTabs();
  const { user } = useSession();
  const insets = useSafeAreaInsets();
  return (
    <View style={[styles.bottom, { paddingBottom: insets.bottom + 6 }]} role="navigation">
      {tabs.map((tab) => (
        <Link key={tab.href} href={tab.href} asChild>
          <Pressable aria-current={tab.active ? 'page' : undefined} accessibilityLabel={tab.label} style={styles.bottomLink}>
            <View style={styles.bottomIcon}>
              {tab.href === '/cuenta' && user?.photo ? (
                <Avatar name={user.firstName} photo={user.photo} size={22} />
              ) : (
                <Icon name={tab.icon} size={22} color={tab.active ? colors.routeText : colors.soft} />
              )}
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
  top: { backgroundColor: colors.page, borderBottomWidth: 1, borderBottomColor: colors.line, zIndex: 10 },
  topInner: {
    width: '100%',
    maxWidth: BAR_WIDTH,
    alignSelf: 'center',
    height: BAR_HEIGHT,
    paddingHorizontal: 32,
    flexDirection: 'row',
    alignItems: 'center',
  },
  topSide: { flex: 1, minWidth: 0 },
  topLinks: { flexDirection: 'row', gap: 28, height: BAR_HEIGHT },
  topLink: { justifyContent: 'center', height: BAR_HEIGHT },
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
    backgroundColor: colors.surface,
    maxWidth: 220,
  },
  menu: {
    position: 'absolute',
    width: 360,
    maxHeight: '85%',
    borderRadius: radius.lg,
    backgroundColor: colors.surface,
    overflow: 'hidden',
    ...shadow,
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
    backgroundColor: colors.page,
    borderTopWidth: 1,
    borderTopColor: colors.line,
  },
  bottomLink: { flex: 1, alignItems: 'center', gap: 2 },
  bottomIcon: { paddingHorizontal: 18, paddingVertical: 4 },
  bottomText: { fontFamily: fonts.medium, fontSize: 12, color: colors.soft, maxWidth: 88 },
  bottomTextOn: { fontFamily: fonts.bold, color: colors.routeText },
});
