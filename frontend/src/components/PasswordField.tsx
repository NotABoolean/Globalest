import { useState, type ComponentProps } from 'react';
import { View } from 'react-native';
import { tr } from '../i18n';
import { Chip, Field } from './ui';

/** Campo de contraseña con su botón para verla. "isNew" es para elegir una; si no, para escribir la que tienes. */
export default function PasswordField({
  isNew,
  field,
  label = tr('Contraseña'),
  onSubmit,
}: {
  isNew?: boolean;
  field?: Partial<ComponentProps<typeof Field>>;
  label?: string;
  onSubmit?: ComponentProps<typeof Field>['onSubmitEditing'];
}) {
  const [visible, setVisible] = useState(false);
  return (
    <View style={{ gap: 8 }}>
      <Field
        label={label}
        hint={isNew ? tr('Al menos 8 caracteres.') : undefined}
        placeholder={isNew ? tr('Mejor una frase que recuerdes que una palabra rara') : tr('Tu contraseña')}
        {...field}
        secureTextEntry={!visible}
        maxLength={128}
        autoCapitalize="none"
        autoComplete={isNew ? 'new-password' : 'current-password'}
        onSubmitEditing={onSubmit}
      />
      <View style={{ alignItems: 'flex-start' }}>
        <Chip
          label={visible ? tr('Ocultar contraseña') : tr('Ver contraseña')}
          icon={visible ? 'eye-off' : 'eye'}
          onPress={() => setVisible(!visible)}
        />
      </View>
    </View>
  );
}
