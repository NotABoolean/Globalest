import { router, useFocusEffect, useLocalSearchParams } from 'expo-router';
import { useCallback, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import Animated, { FadeInDown } from 'react-native-reanimated';
import { getMyTours, registerUser } from '../../api';
import Page from '../../components/Page';
import { Skeleton } from '../../components/Skeleton';
import TourCard from '../../components/TourCard';
import { Button, Chip, Field, Icon, LoadError, T, Touch } from '../../components/ui';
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

const EMPTY = {
  username: '', firstName: '', lastName: '', secondLastName: '', email: '', password: '', companyName: '',
};

const SAFE_ID_PATTERN = /^[0-9a-fA-F-]{8,64}$/;

function Access() {
  const { signIn } = useSession();
  const toast = useToast();
  const params = useLocalSearchParams();
  const rawVolver = Array.isArray(params.volver) ? params.volver[0] : params.volver;
  const volver = typeof rawVolver === 'string' && SAFE_ID_PATTERN.test(rawVolver) ? rawVolver : null; // id del tour que se estaba reservando, si lo hay
  const [isNew, setIsNew] = useState(false);
  const [role, setRole] = useState('TRAVELER');
  const [form, setForm] = useState({ ...EMPTY, identifier: '' });
  const [errors, setErrors] = useState({});
  const [sending, setSending] = useState(false);
  const isCompany = role === 'COMPANY';

  /** Une un campo del formulario con su valor y su error. Al corregirlo, el error desaparece. */
  const field = (name) => ({
    value: form[name],
    error: errors[name],
    onChangeText: (value) => {
      setForm((f) => ({ ...f, [name]: value }));
      setErrors((e) => ({ ...e, [name]: undefined }));
    },
  });

  function findErrors() {
    const required = isNew
      ? ['username', 'firstName', 'lastName', 'email', 'password', ...(isCompany ? ['companyName'] : [])]
      : ['identifier', 'password'];
    const found = {};
    for (const name of required) if (!form[name].trim()) found[name] = 'Rellena este campo.';
    if (isNew && !found.password && form.password.length < 8) found.password = 'Usa al menos 8 caracteres.';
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
      toast(`Hola, ${me.firstName}.`);
      // Vuelve a la misma ficha que estaba abierta, con las plazas que ya habías elegido.
      if (volver) router.dismissTo({ pathname: '/tour/[id]', params: { id: volver } });
      else router.navigate('/');
    } catch (err) {
      // Si el backend dice qué campo está mal, el aviso sale junto a ese campo.
      const byField = Object.fromEntries((err.violations ?? []).map((v) => [v.field, v.message]));
      if (err.code === 'DUPLICATE_COMPANY_NAME') byField.companyName = err.message;
      if (Object.keys(byField).length) setErrors(byField);
      else toast(err);
    } finally {
      setSending(false);
    }
  }

  return (
    <Page width={460}>
      <View style={{ gap: 6 }}>
        <T variant="title">{isNew ? 'Crea tu cuenta' : 'Entra en tu cuenta'}</T>
        <T color="soft">
          {volver ? 'En cuanto entres, te llevamos de vuelta al tour.' : 'Para reservar, opinar y publicar tus propios tours.'}
        </T>
      </View>

      {isNew ? (
        <Animated.View key="new" entering={FadeInDown.duration(220)} style={{ gap: 18 }}>
          <View style={{ flexDirection: 'row', gap: 12 }}>
            <RoleCard icon="user" title="Viajero" text="A título personal" selected={!isCompany} onPress={() => setRole('TRAVELER')} />
            <RoleCard icon="briefcase" title="Empresa" text="Con nombre comercial" selected={isCompany} onPress={() => setRole('COMPANY')} />
          </View>
          {isCompany && <Field label="Nombre de la empresa" {...field('companyName')} maxLength={150} autoComplete="organization" />}
          <Field label="Nombre" {...field('firstName')} maxLength={100} autoComplete="given-name" />
          <Field label="Primer apellido" {...field('lastName')} maxLength={100} autoComplete="family-name" />
          <Field label="Segundo apellido (opcional)" {...field('secondLastName')} maxLength={100} />
          <Field label="Nombre de usuario" hint="Es el que verán los demás." {...field('username')} maxLength={50} autoCapitalize="none" autoCorrect={false} autoComplete="username-new" />
          <Field label="Correo electrónico" {...field('email')} maxLength={255} autoCapitalize="none" keyboardType="email-address" autoComplete="email" />
          <Password isNew field={field('password')} onSubmit={submit} />
        </Animated.View>
      ) : (
        <Animated.View key="login" entering={FadeInDown.duration(220)} style={{ gap: 18 }}>
          <Field label="Usuario o correo electrónico" {...field('identifier')} autoCapitalize="none" autoCorrect={false} autoComplete="username" />
          <Password field={field('password')} onSubmit={submit} />
        </Animated.View>
      )}

      <Button title={isNew ? 'Crear cuenta' : 'Entrar'} loading={sending} onPress={submit} />
      <Button
        kind="white"
        title={isNew ? 'Ya tengo cuenta' : 'Crear una cuenta nueva'}
        disabled={sending}
        onPress={() => {
          setErrors({});
          setIsNew(!isNew);
        }}
      />
    </Page>
  );
}

function Password({ isNew, field, onSubmit }) {
  const [visible, setVisible] = useState(false);
  return (
    <View style={{ gap: 8 }}>
      <Field
        label="Contraseña"
        hint={isNew ? 'Al menos 8 caracteres.' : undefined}
        {...field}
        secureTextEntry={!visible}
        maxLength={128}
        autoCapitalize="none"
        autoComplete={isNew ? 'new-password' : 'current-password'}
        onSubmitEditing={onSubmit}
      />
      <View style={{ alignItems: 'flex-start' }}>
        <Chip label={visible ? 'Ocultar contraseña' : 'Ver contraseña'} icon={visible ? 'eye-off' : 'eye'} onPress={() => setVisible(!visible)} />
      </View>
    </View>
  );
}

function RoleCard({ icon, title, text, selected, onPress }) {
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

function Profile({ user }) {
  const { signOut } = useSession();
  const toast = useToast();
  const { medium, wide } = useLayout();
  const [tours, setTours] = useState(null);
  const [failed, setFailed] = useState(false);
  const [leaving, setLeaving] = useState(false);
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
    }, [load])
  );

  return (
    <Page>
      <View style={styles.profile}>
        <View style={styles.avatar}>
          <T variant="title" color="white">{user.firstName.charAt(0).toUpperCase()}</T>
        </View>
        <View style={{ flex: 1, minWidth: 200 }}>
          <T variant="title">{[user.firstName, user.lastName].join(' ')}</T>
          <T color="soft">
            @{user.username} · {user.role === 'COMPANY' ? `Empresa: ${user.companyName}` : 'Viajero'}
          </T>
          <T color="soft">{user.email}</T>
        </View>
        <Button
          kind="quiet"
          icon="log-out"
          title="Salir"
          loading={leaving}
          onPress={async () => {
            setLeaving(true);
            try {
              await signOut();
              toast('Has cerrado la sesión.');
            } catch (err) {
              setLeaving(false);
              toast(err);
            }
          }}
        />
      </View>

      <View style={styles.head}>
        <T variant="heading">Mis tours</T>
        <Button small icon="plus" title="Nuevo tour" onPress={() => router.navigate('/publicar')} />
      </View>
      {!tours && failed && <LoadError onRetry={load} />}
      {!tours && !failed && <Skeleton style={{ height: 200, borderRadius: radius.lg }} />}
      {tours?.length === 0 && <T color="soft">Aún no has publicado ninguno.</T>}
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
  profile: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: 20 },
  avatar: {
    width: 76,
    height: 76,
    borderRadius: 38,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.primary,
  },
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
