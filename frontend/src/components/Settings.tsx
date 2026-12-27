import { router, type Href } from 'expo-router';
import { useState, type ReactNode } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';
import { LANGUAGES, lang, tr } from '../i18n';
import { useSession } from '../session';
import { colors, radius, useChosenTheme, type ThemeName } from '../theme';
import { useToast } from '../toast';
import { VERSION } from '../version';
import Avatar from './Avatar';
import { changeLanguage, changeTheme } from './ThemeFade';
import { Choice, Dropdown, Icon, T, Touch, type IconName } from './ui';

const themes = (): { id: ThemeName | null; label: string }[] => [
  { id: null, label: tr('Sistema') },
  { id: 'light', label: tr('Claro') },
  { id: 'dark', label: tr('Oscuro') },
];

/**
 * Todos los ajustes. Es la misma lista en los dos sitios donde sale: el menú de la barra, en el ordenador, y
 * la pantalla /ajustes, en el móvil. "onLeave" se llama al ir a otra pantalla, para cerrar el menú.
 */
export default function Settings({ onLeave }: { onLeave?: () => void }) {
  const { user, signOut } = useSession();
  const toast = useToast();
  const chosenTheme = useChosenTheme();
  const [leaving, setLeaving] = useState(false);

  function go(href: Href) {
    onLeave?.();
    router.push(href);
  }

  async function leave() {
    setLeaving(true);
    try {
      await signOut();
      onLeave?.();
      toast(tr('Has cerrado la sesión.'));
      router.navigate('/');
    } catch (err) {
      toast(err);
    } finally {
      setLeaving(false);
    }
  }

  return (
    <View style={{ gap: 20 }}>
      <View>
        {user ? (
          <>
            <Row onPress={() => go('/cuenta')} label={tr('Mi cuenta')} left={<Avatar name={user.firstName} photo={user.photo} size={40} />}>
              <T variant="strong" numberOfLines={1}>{user.firstName} {user.lastName}</T>
              <T variant="small" color="soft" numberOfLines={1}>@{user.username}</T>
            </Row>
            <Row icon="edit-2" text={tr('Editar mis datos')} onPress={() => go('/perfil')} />
          </>
        ) : (
          <Row icon="log-in" text={tr('Entrar o crear cuenta')} onPress={() => go('/cuenta')} />
        )}
      </View>

      <Choice
        label={tr('Apariencia')}
        options={themes()}
        value={chosenTheme}
        onChange={changeTheme}
      />
      <Dropdown
        label={tr('Idioma')}
        options={LANGUAGES}
        value={lang}
        onChange={(language) => {
          if (language === lang) return;
          onLeave?.();
          changeLanguage(language);
        }}
      />

      <View>
        <Row icon="info" text={tr('Sobre Globalest')} value={VERSION} onPress={() => go('/informacion')} />
        {user && <Row icon="log-out" text={tr('Cerrar sesión')} busy={leaving} onPress={leave} last />}
      </View>
    </View>
  );
}

/** Una fila que lleva a otro sitio. */
function Row({
  icon,
  left,
  text,
  value,
  label,
  busy,
  last,
  onPress,
  children,
}: {
  icon?: IconName;
  left?: ReactNode;
  text?: string;
  value?: string;
  label?: string;
  busy?: boolean;
  last?: boolean;
  onPress: () => void;
  children?: ReactNode;
}) {
  return (
    <Touch
      onPress={onPress}
      disabled={busy}
      scale={0.99}
      accessibilityLabel={label ?? text}
      style={({ hovered }) => [styles.row, hovered && { backgroundColor: colors.mist }]}
    >
      {left ?? (icon && <View style={styles.icon}><Icon name={icon} size={19} /></View>)}
      <View style={{ flex: 1, minWidth: 0 }}>{children ?? <T variant="strong">{text}</T>}</View>
      {value && <T variant="small" color="soft">{value}</T>}
      {busy ? <ActivityIndicator size="small" color={colors.ink} /> : !last && <Icon name="chevron-right" size={18} color={colors.soft} />}
    </Touch>
  );
}

const styles = StyleSheet.create({
  // Los márgenes negativos dejan el texto alineado con el resto y el fondo, al pasar el ratón, algo más ancho.
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 14,
    minHeight: 54,
    marginHorizontal: -10,
    paddingHorizontal: 10,
    paddingVertical: 8,
    borderRadius: radius.md,
  },
  icon: { width: 40, alignItems: 'center' },
});
