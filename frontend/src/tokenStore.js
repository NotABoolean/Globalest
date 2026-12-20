import * as SecureStore from 'expo-secure-store';

// En el móvil, el token de renovación se guarda en el almacén cifrado del sistema (Keychain o Keystore).
const KEY = 'globalest.refresh';

export const loadToken = () => SecureStore.getItemAsync(KEY);
export const saveToken = (token) =>
  token ? SecureStore.setItemAsync(KEY, token) : SecureStore.deleteItemAsync(KEY);

// En el móvil no hay pestañas: estas dos funciones solo hacen falta en la web.
export const onSessionChangeElsewhere = () => () => {};
export const inTurn = (task) => task();
