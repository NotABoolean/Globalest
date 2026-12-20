import * as SecureStore from 'expo-secure-store';

// En el móvil, la sesión se guarda en el almacén cifrado del sistema (Keychain o Keystore).
const KEY = 'globalest.refresh';

export const loadToken = () => SecureStore.getItemAsync(KEY);
export const saveToken = (token) =>
  token ? SecureStore.setItemAsync(KEY, token) : SecureStore.deleteItemAsync(KEY);
