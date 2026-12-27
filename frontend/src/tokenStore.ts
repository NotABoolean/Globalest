import * as SecureStore from 'expo-secure-store';

// En el móvil, el token de renovación se guarda en el almacén cifrado del sistema (Keychain o Keystore).
const KEY = 'globalest.refresh';

export const loadToken = (): Promise<string | null> => SecureStore.getItemAsync(KEY);
export const saveToken = (token: string | null | undefined): Promise<void> =>
  token ? SecureStore.setItemAsync(KEY, token) : SecureStore.deleteItemAsync(KEY);

// En el móvil no hay pestañas: estas dos funciones solo hacen falta en la web.
export const onSessionChangeElsewhere = (_listener: () => void): (() => void) => () => {};
export const inTurn = <T>(task: () => Promise<T>): Promise<T> => task();
