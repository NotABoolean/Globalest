import { Redirect } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { changePassword, removeMyPhoto, updateMe } from '../api';
import Avatar from '../components/Avatar';
import PasswordField from '../components/PasswordField';
import { Skeleton } from '../components/Skeleton';
import SubPage from '../components/SubPage';
import { Button, Field, T } from '../components/ui';
import { tr } from '../i18n';
import { pickProfilePhoto, uploadProfilePhoto } from '../photos';
import SeoHead from '../seo/SeoHead';
import { useSession } from '../session';
import { colors } from '../theme';
import { useToast } from '../toast';

/** Editar mis datos: la foto, el perfil y la contraseña. Cada parte se guarda por separado. */
export default function EditProfile() {
  const { user, ready } = useSession();
  if (ready && !user) return <Redirect href="/cuenta" />;
  return (
    <SubPage title={tr('Editar mis datos')}>
      <SeoHead title={tr('Editar mis datos')} noIndex />
      {user ? (
        <>
          <Photo user={user} />
          <Details user={user} />
          <NewPassword user={user} />
        </>
      ) : (
        <Skeleton style={{ height: 320 }} />
      )}
    </SubPage>
  );
}

function Photo({ user }) {
  const { updateUser } = useSession();
  const toast = useToast();
  const [busy, setBusy] = useState(null); // 'change' o 'remove'

  async function run(kind, task, done) {
    setBusy(kind);
    try {
      const updated = await task();
      if (updated) {
        updateUser(updated);
        toast(done);
      }
    } catch (err) {
      toast(err);
    } finally {
      setBusy(null);
    }
  }

  const change = () =>
    run('change', async () => {
      const chosen = await pickProfilePhoto();
      return chosen && uploadProfilePhoto(chosen);
    }, tr('Foto cambiada.'));

  return (
    <View style={{ flexDirection: 'row', alignItems: 'center', gap: 20 }}>
      <Avatar name={user.firstName} photo={user.photo} size={96} />
      <View style={{ flex: 1, gap: 10 }}>
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
          <Button
            small
            kind="quiet"
            icon="camera"
            title={user.photo ? tr('Cambiar foto') : tr('Añadir foto')}
            loading={busy === 'change'}
            disabled={busy === 'remove'}
            onPress={change}
          />
          {user.photo && (
            <Button
              small
              kind="white"
              title={tr('Quitar')}
              accessibilityLabel={tr('Quitar la foto')}
              loading={busy === 'remove'}
              disabled={busy === 'change'}
              onPress={() => run('remove', removeMyPhoto, tr('Foto quitada.'))}
            />
          )}
        </View>
        <T variant="small" color="soft">{tr('La ve todo el mundo, en tus tours y en tus opiniones.')}</T>
      </View>
    </View>
  );
}

/** Un formulario: une cada campo con su valor y su error. Al corregirlo, el error desaparece. */
function useForm(initial) {
  const [form, setForm] = useState(initial);
  const [errors, setErrors] = useState({});
  const field = (name) => ({
    value: form[name],
    error: errors[name],
    onChangeText: (value) => {
      setForm((f) => ({ ...f, [name]: value }));
      setErrors((e) => ({ ...e, [name]: undefined }));
    },
  });
  /** Apunta los campos vacíos y dice si están todos. */
  const complete = (names) => {
    const empty = Object.fromEntries(names.filter((n) => !form[n].trim()).map((n) => [n, tr('Rellena este campo.')]));
    setErrors(empty);
    return Object.keys(empty).length === 0;
  };
  return { form, setForm, field, complete, setErrors };
}

const FIELD_OF_ERROR = {
  DUPLICATE_USERNAME: 'username',
  DUPLICATE_EMAIL: 'email',
  DUPLICATE_COMPANY_NAME: 'companyName',
  WRONG_PASSWORD: 'currentPassword',
  WEAK_PASSWORD: 'newPassword',
};

/** Pone cada error del backend junto a su campo. Devuelve false si no es de ninguno. */
function showErrors(err, setErrors) {
  const byField = Object.fromEntries((err.violations ?? []).map((v) => [v.field, v.message]));
  if (FIELD_OF_ERROR[err.code]) byField[FIELD_OF_ERROR[err.code]] = err.message;
  setErrors(byField);
  return Object.keys(byField).length > 0;
}

function Details({ user }) {
  const { updateUser } = useSession();
  const toast = useToast();
  const isCompany = user.role === 'COMPANY';
  const { form, setForm, field, complete, setErrors } = useForm({
    username: user.username,
    firstName: user.firstName,
    lastName: user.lastName,
    secondLastName: user.secondLastName ?? '',
    email: user.email,
    companyName: user.companyName ?? '',
    currentPassword: '',
  });
  const [saving, setSaving] = useState(false);
  const newEmail = form.email.trim().toLowerCase() !== user.email;

  async function save() {
    const required = ['firstName', 'lastName', 'username', 'email'];
    if (isCompany) required.push('companyName');
    if (newEmail) required.push('currentPassword');
    if (!complete(required)) return;

    setSaving(true);
    try {
      updateUser(
        await updateMe({
          username: form.username.trim(),
          firstName: form.firstName.trim(),
          lastName: form.lastName.trim(),
          secondLastName: form.secondLastName.trim() || null,
          email: form.email.trim(),
          companyName: isCompany ? form.companyName.trim() : null,
          currentPassword: newEmail ? form.currentPassword : null,
        })
      );
      setForm((f) => ({ ...f, currentPassword: '' }));
      toast(tr('Datos guardados.'));
    } catch (err) {
      if (!showErrors(err, setErrors)) toast(err);
    } finally {
      setSaving(false);
    }
  }

  return (
    <View style={styles.section}>
      {isCompany && <Field label={tr('Nombre de la empresa')} {...field('companyName')} maxLength={150} autoComplete="organization" />}
      <Field label={tr('Nombre')} {...field('firstName')} maxLength={100} autoComplete="given-name" />
      <Field label={tr('Primer apellido')} {...field('lastName')} maxLength={100} autoComplete="family-name" />
      <Field label={tr('Segundo apellido (opcional)')} {...field('secondLastName')} maxLength={100} />
      <Field label={tr('Nombre de usuario')} hint={tr('Es el que verán los demás.')} {...field('username')} maxLength={50} autoCapitalize="none" autoCorrect={false} autoComplete="username" />
      <Field label={tr('Correo electrónico')} {...field('email')} maxLength={255} autoCapitalize="none" keyboardType="email-address" autoComplete="email" />
      {newEmail && <PasswordField label={tr('Tu contraseña, para confirmar el correo nuevo')} field={field('currentPassword')} onSubmit={save} />}
      <Button title={tr('Guardar cambios')} loading={saving} onPress={save} />
    </View>
  );
}

function NewPassword({ user }) {
  const { signIn } = useSession();
  const toast = useToast();
  const { form, setForm, field, complete, setErrors } = useForm({ currentPassword: '', newPassword: '' });
  const [saving, setSaving] = useState(false);

  async function save() {
    if (!complete(['currentPassword', 'newPassword'])) return;
    if (form.newPassword.length < 8) {
      setErrors({ newPassword: tr('Usa al menos 8 caracteres.') });
      return;
    }
    setSaving(true);
    try {
      await changePassword(form.currentPassword, form.newPassword);
      // Se han cerrado todas las sesiones, también esta: se vuelve a entrar sin que se note.
      await signIn(user.username, form.newPassword);
      setForm({ currentPassword: '', newPassword: '' });
      toast(tr('Contraseña cambiada.'));
    } catch (err) {
      if (!showErrors(err, setErrors)) toast(err);
    } finally {
      setSaving(false);
    }
  }

  return (
    <View style={[styles.section, styles.divided]}>
      <View style={{ gap: 4 }}>
        <T variant="heading">{tr('Cambiar la contraseña')}</T>
        <T variant="small" color="soft">{tr('Se cerrará la sesión en tus otros dispositivos.')}</T>
      </View>
      <PasswordField label={tr('Contraseña actual')} field={field('currentPassword')} />
      <PasswordField isNew label={tr('Contraseña nueva')} field={field('newPassword')} onSubmit={save} />
      <Button kind="quiet" title={tr('Cambiar la contraseña')} loading={saving} onPress={save} />
    </View>
  );
}

const styles = StyleSheet.create({
  section: { gap: 18 },
  divided: { marginTop: 12, paddingTop: 28, borderTopWidth: 1, borderTopColor: colors.line },
});
