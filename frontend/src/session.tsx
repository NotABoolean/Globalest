import {
  createContext,
  use,
  useEffect,
  useMemo,
  useState,
  type Dispatch,
  type ReactNode,
  type SetStateAction,
} from 'react';
import { Platform } from 'react-native';
import {
  DEMO_MODE,
  getMe,
  listenTokens,
  loginUser,
  logoutUser,
  refreshTokens,
  setTokens,
  type User,
} from './api';
import { isDemoSignedOut } from './demo/demoApi';
import { loadToken, onSessionChangeElsewhere, saveToken } from './tokenStore';
import { clearTourCache } from './tourCache';

export type SessionValue = {
  user: User | null;
  ready: boolean;
  updateUser: Dispatch<SetStateAction<User | null>>;
  signIn: (identifier: string, password: string) => Promise<User>;
  signOut: () => Promise<void>;
};

/**
 * La sesión: quién ha entrado en la aplicación. Cualquier pantalla la lee con useSession().
 *
 * "user" es null si eres invitado. "ready" es false solo al arrancar, mientras se comprueba si
 * quedaba una sesión guardada: evita enseñar "Entra" un instante a quien ya había entrado.
 */
const IS_WEB = Platform.OS === 'web';
const SessionContext = createContext<SessionValue | null>(null);

export function useSession(): SessionValue {
  const ctx = use(SessionContext);
  if (ctx === null) throw new Error('useSession debe usarse dentro de SessionProvider');
  return ctx;
}

export function SessionProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    // api.ts avisa cuando renueva los tokens o cuando ya no valen. En el móvil hay que guardar el nuevo;
    // en la web ya lo ha hecho el navegador con la cookie.
    listenTokens((tokens) => {
      if (!tokens) {
        saveToken(null);
        setUser(null);
      } else if (!IS_WEB) {
        saveToken(tokens.refreshToken);
      }
    });

    // Al arrancar se intenta recuperar la sesión guardada (en móvil desde SecureStore; en web con la
    // cookie HttpOnly del backend). También escuchamos cambios en otras pestañas para sincronizar el
    // cierre o inicio de sesión en tiempo real.
    async function restore() {
      try {
        if (DEMO_MODE) {
          if (isDemoSignedOut()) {
            setTokens(null);
            setUser(null);
          } else {
            await refreshTokens();
            setUser(await getMe());
          }
          return;
        }
        const saved = await loadToken();
        if (saved) {
          await refreshTokens(saved);
          setUser(await getMe());
        } else {
          setTokens(null);
          setUser(null);
        }
      } catch {
        // La sesión guardada ya no sirve o no hay conexión: se entra como invitado.
      } finally {
        setReady(true);
      }
    }
    restore();
    return onSessionChangeElsewhere(restore);
  }, []);

  const value = useMemo<SessionValue>(
    () => ({
      user,
      ready,
      /** Tras editar el perfil: el backend devuelve los datos nuevos y se ven en toda la aplicación. */
      updateUser: setUser,
      async signIn(identifier, password) {
        const { accessToken, refreshToken } = await loginUser(identifier, password);
        setTokens({ accessToken, refreshToken });
        try {
          const me = await getMe();
          await saveToken(IS_WEB ? me.id : refreshToken);
          setUser(me);
          return me;
        } catch (err) {
          setTokens(null);
          await saveToken(null);
          if (IS_WEB) {
            await logoutUser().catch(() => {});
          }
          throw err;
        }
      },
      /**
       * En el móvil, aunque el servidor falle, la sesión se borra del dispositivo. En la web la cookie
       * solo la puede borrar el backend: se llama siempre aunque falte el marcador de localStorage, y si
       * no responde se avisa en vez de aparentar que has salido.
       */
      async signOut() {
        const saved = await loadToken();
        if (IS_WEB || saved) {
          await logoutUser(saved).catch((err) => {
            if (IS_WEB) throw err;
          });
        }
        setTokens(null);
        await saveToken(null);
        clearTourCache();
        setUser(null);
      },
    }),
    [user, ready],
  );

  return <SessionContext value={value}>{children}</SessionContext>;
}
