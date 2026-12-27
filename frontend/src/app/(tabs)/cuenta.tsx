import { router, useFocusEffect, useLocalSearchParams } from 'expo-router';
import { useCallback, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import Animated, { FadeInDown } from 'react-native-reanimated';
import { getMyTours, registerUser, type FieldViolation, type Tour, type User, type UserRole } from '../../api';
import Avatar from '../../components/Avatar';
import Page from '../../components/Page';
import PasswordField from '../../components/PasswordField';
import { Skeleton } from '../../components/Skeleton';
import TourCard from '../../components/TourCard';
import { Button, Field, Icon, IconButton, LoadError, T, Touch, type IconName } from '../../components/ui';
import { tr } from '../../i18n';
import { passwordProblem } from '../../passwordStrength';
import { safeId } from '../../safeId';
import SeoHead from '../../seo/SeoHead';
import { useSession } from '../../session';
import { colors, radius, useLayout } from '../../theme';
import { useToast } from '../../toast';
import { rememberTours } from '../../tourCache';

/** Cuenta: si eres invitado, entrar o registrarte; si ya has entrado, tu perfil y tus tours. */
export default function Account() {
  const { user, ready } = useSession();
  if (!ready) {
    return (
      <Page width={460}>
        <Skeleton style={{ height: 40, width: '60%' }} />
        <Skeleton style={{ height: 220 }} />
      </Page>
    );
  }
  return user ? <Profile user={user} /> : <Access />;
}

/** En el móvil, el botón que abre los ajustes. En el ordenador ya están en la barra de arriba. */
function MenuButton() {
  const { wide } = useLayout();
  return wide ? null : <IconButton name="menu" label={tr('Ajustes')} onPress={() => router.push('/ajustes')} />;
}

const EMPTY = {
  username: '', firstName: '', lastName: '', secondLastName: '', email: '', password: '', companyName: '',
};

type FormFields = typeof EMPTY & { identifier: string };

function Access() {
  const { signIn } = useSession();
  const toast = useToast();
  const params = useLocalSearchParams();
  const volver = safeId(params.volver); // id del tour que se estaba reservando, si lo hay
  const salida = safeId(params.salida);
  const rawPlazas = Array.isArray(params.plazas) ? params.plazas[0] : params.plazas;
  const plazas = typeof rawPlazas === 'string' && /^\d{1,2}$/.test(rawPlazas) ? rawPlazas : null;
  // Un mismo formulario sirve para iniciar sesión o registrarse ("isNew"). Si el usuario elige
  // "COMPANY", el nombre comercial pasa a ser obligatorio tanto aquí como en el backend.
  const [isNew, setIsNew] = useState(false);
  const [role, setRole] = useState<UserRole>('TRAVELER');
  const [form, setForm] = useState<FormFields>({ ...EMPTY, identifier: '' });
  const [errors, setErrors] = useState<Record<string, string | undefined>>({});
  const [sending, setSending] = useState(false);
  const isCompany = role === 'COMPANY';
  const personal = [form.username, form.firstName, form.lastName, form.secondLastName, form.email, form.companyName];

  /** Une un campo del formulario con su valor y su error. Al corregirlo, el error desaparece. */
  const field = (name: keyof FormFields) => ({
    value: form[name],
    error: errors[name],
    onChangeText: (value: string) => {
      setForm((f) => ({ ...f, [name]: value }));
      setErrors((e) => ({ ...e, [name]: undefined }));
    },
  });

  function findErrors(): Record<string, string> {
    const required: (keyof FormFields)[] = isNew
      ? ['username', 'firstName', 'lastName', 'email', 'password', ...(isCompany ? (['companyName'] as const) : [])]
      : ['identifier', 'password'];
    const found: Record<string, string> = {};
    for (const name of required) if (!form[name].trim()) found[name] = tr('Rellena este campo.');
    const problem = isNew && !found.password && passwordProblem(form.password, personal);
    if (problem) found.password = problem;
    return found;
  }

  async function submit() {
    const found = findErrors();
    setErrors(found);
    if (Object.keys(found).length) return;

    setSending(true);
    try {
      if (isNew) {
        await registerUser({
          username: form.username.trim(),
          firstName: form.firstName.trim(),
          lastName: form.lastName.trim(),
          secondLastName: form.secondLastName.trim() || null,
          email: form.email.trim(),
          password: form.password,
          role,
          companyName: isCompany ? form.companyName.trim() : null,
        });
      }
      const me = await signIn((isNew ? form.username : form.identifier).trim(), form.password);
      toast(tr('Hola, {name}.', { name: me.firstName }));
      // Si el usuario llegó desde la ficha de un tour intentando reservar, vuelve a ella con su selección.
      if (volver) {
        router.dismissTo({
          pathname: '/tour/[id]',
          params: { id: volver, ...(salida ? { salida } : {}), ...(plazas ? { plazas } : {}) },
        });
      } else {
        router.navigate('/');
      }
    } catch (err) {
      // Si el backend dice qué campo está mal, el aviso sale junto a ese campo.
      const violations =
        err && typeof err === 'object' && 'violations' in err && Array.isArray(err.violations)
          ? (err.violations as FieldViolation[])
          : [];
      const byField: Record<string, string | undefined> = Object.fromEntries(violations.map((v) => [v.field, v.message]));
      if (err instanceof Error && 'code' in err) {
        if (err.code === 'DUPLICATE_COMPANY_NAME') byField.companyName = err.message;
        if (err.code === 'WEAK_PASSWORD') byField.password = err.message;
      }
      if (Object.keys(byField).length) setErrors(byField);
      else toast(err);
    } finally {
      setSending(false);
    }
  }

  return (
    <Page width={460}>
      <SeoHead title={tr('Entrar o crear cuenta')} noIndex />
      <View style={{ gap: 6 }}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 12 }}>
          <T variant="title" style={{ flex: 1 }}>{isNew ? tr('Crea tu cuenta') : tr('Entra en tu cuenta')}</T>
          <MenuButton />
        </View>
        <T color="soft">
          {volver ? tr('En cuanto entres, te llevamos de vuelta al tour.') : tr('Para reservar, opinar y publicar tus propios tours.')}
        </T>
      </View>

      {isNew ? (
        <Animated.View key="new" entering={FadeInDown.duration(220)} style={{ gap: 18 }}>
          <View role="radiogroup" aria-label={tr('Tipo de cuenta')} style={{ flexDirection: 'row', gap: 12 }}>
            <RoleCard icon="user" title={tr('Viajero')} text={tr('A título personal')} selected={!isCompany} onPress={() => setRole('TRAVELER')} />
            <RoleCard icon="briefcase" title={tr('Empresa')} text={tr('Con nombre comercial')} selected={isCompany} onPress={() => setRole('COMPANY')} />
          </View>
          {isCompany && <Field label={tr('Nombre de la empresa')} {...field('companyName')} maxLength={150} autoComplete="organization" placeholder={tr('Ej.: Explora Madrid')} />}
          <Field label={tr('Nombre')} {...field('firstName')} maxLength={100} autoComplete="given-name" placeholder={tr('Ej.: Lucía')} />
          <Field label={tr('Primer apellido')} {...field('lastName')} maxLength={100} autoComplete="family-name" placeholder={tr('Ej.: Fernández')} />
          <Field label={tr('Segundo apellido (opcional)')} {...field('secondLastName')} maxLength={100} placeholder={tr('Ej.: Ruiz')} />
          <Field label={tr('Nombre de usuario')} hint={tr('Es el que verán los demás.')} {...field('username')} maxLength={50} autoCapitalize="none" autoCorrect={false} autoComplete="username-new" placeholder={tr('Ej.: lucia_viajera')} />
          <Field label={tr('Correo electrónico')} {...field('email')} maxLength={255} autoCapitalize="none" keyboardType="email-address" autoComplete="email" placeholder={tr('Ej.: lucia@example.com')} />
          <PasswordField isNew personal={personal} field={field('password')} onSubmit={submit} />
        </Animated.View>
      ) : (
        <Animated.View key="login" entering={FadeInDown.duration(220)} style={{ gap: 18 }}>
          <Field label={tr('Usuario o correo electrónico')} {...field('identifier')} autoCapitalize="none" autoCorrect={false} autoComplete="username" placeholder={tr('lucia_viajera o lucia@example.com')} />
          <PasswordField field={field('password')} onSubmit={submit} />
        </Animated.View>
      )}

      <Button title={isNew ? tr('Crear cuenta') : tr('Entrar')} loading={sending} onPress={submit} />
      <Button
        kind="white"
        title={isNew ? tr('Ya tengo cuenta') : tr('Crear una cuenta nueva')}
        disabled={sending}
        onPress={() => {
          setErrors({});
          setIsNew(!isNew);
        }}
      />
    </Page>
  );
}

function RoleCard({
  icon,
  title,
  text,
  selected,
  onPress,
}: {
  icon: IconName;
  title: string;
  text: string;
  selected: boolean;
  onPress: () => void;
}) {
  return (
    <Touch
      role="radio"
      aria-checked={selected}
      onPress={onPress}
      containerStyle={{ flex: 1 }}
      style={[styles.role, selected && { borderColor: colors.primary, backgroundColor: colors.tint }]}
    >
      <Icon name={icon} color={colors.primary} />
      <T variant="strong">{title}</T>
      <T variant="small" color="soft">{text}</T>
    </Touch>
  );
}

function Profile({ user }: { user: User }) {
  const toast = useToast();
  const { width, medium, wide } = useLayout();
  const narrow = width < 380;
  const [tours, setTours] = useState<Tour[] | null>(null);
  const [failed, setFailed] = useState(false);
  const columns = wide ? 3 : medium ? 2 : 1;

  const load = useCallback(async () => {
    try {
      const mine = await getMyTours();
      rememberTours(mine);
      setTours(mine);
      setFailed(false);
    } catch (err) {
      setFailed(true);
      toast(err);
    }
  }, [toast]);

  useFocusEffect(
    useCallback(() => {
      load();
    }, [load]),
  );

  return (
    <Page>
      <SeoHead title={tr('Mi cuenta')} noIndex />
      <View style={[styles.profile, narrow && { gap: 12 }]}>
        <Avatar name={user.firstName} photo={user.photo} size={narrow ? 56 : 76} />
        <View style={{ flex: 1, minWidth: 0 }}>
          <T variant="title">{[user.firstName, user.lastName].join(' ')}</T>
          <T color="soft">
            @{user.username} · {user.role === 'COMPANY' ? tr('Empresa: {name}', { name: user.companyName }) : tr('Viajero')}
          </T>
          <T color="soft">{user.email}</T>
        </View>
        {wide ? <Button kind="quiet" icon="edit-2" title={tr('Editar mis datos')} onPress={() => router.push('/perfil')} /> : <MenuButton />}
      </View>

      <View style={styles.head}>
        <T variant="heading">{tr('Mis tours')}</T>
        <Button small icon="plus" title={tr('Nuevo tour')} onPress={() => router.navigate('/publicar')} />
      </View>
      {!tours && failed && <LoadError onRetry={load} />}
      {!tours && !failed && <Skeleton style={{ height: 200, borderRadius: radius.lg }} />}
      {tours?.length === 0 && <T color="soft">{tr('Aún no has publicado ninguno.')}</T>}
      <View style={styles.grid}>
        {tours?.map((tour) => (
          <View key={tour.id} style={{ width: `${100 / columns}%`, paddingHorizontal: 10 }}>
            <TourCard tour={tour} />
          </View>
        ))}
      </View>
    </Page>
  );
}

const styles = StyleSheet.create({
  role: { gap: 4, padding: 16, borderRadius: radius.md, borderWidth: 1, borderColor: colors.line },
  profile: { flexDirection: 'row', alignItems: 'center', gap: 20 },
  head: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginTop: 16,
    paddingTop: 28,
    borderTopWidth: 1,
    borderTopColor: colors.line,
  },
  grid: { flexDirection: 'row', flexWrap: 'wrap', marginHorizontal: -10, rowGap: 32 },
});
