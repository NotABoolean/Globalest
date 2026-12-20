import { createContext, use, useEffect, useMemo, useState } from 'react';
import { getMe, listenTokens, loginUser, logoutUser, refreshTokens, setTokens } from './api';
import { loadToken, saveToken } from './tokenStore';

/**
 * La sesión: quién ha entrado en la aplicación. Cualquier pantalla la lee con useSession().
 *
 * "user" es null si eres invitado. "ready" es false solo al arrancar, mientras se comprueba si
 * quedaba una sesión guardada: evita enseñar "Entra" un instante a quien ya había entrado.
 */
const SessionContext = createContext(null);
export const useSession = () => use(SessionContext);

export function SessionProvider({ children }) {
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    // api.js avisa cuando renueva los tokens (hay que guardar el nuevo) o cuando ya no valen.
    listenTokens((tokens) => {
      saveToken(tokens?.refreshToken ?? null);
      if (!tokens) setUser(null);
    });

    (async () => {
      try {
        const saved = await loadToken();
        if (saved) {
          await refreshTokens(saved);
          setUser(await getMe());
        }
      } catch {
        // La sesión guardada ya no sirve o no hay conexión: se entra como invitado.
      } finally {
        setReady(true);
      }
    })();
  }, []);

  const value = useMemo(
    () => ({
      user,
      ready,
      async signIn(identifier, password) {
        const { accessToken, refreshToken } = await loginUser(identifier, password);
        setTokens({ accessToken, refreshToken });
        const me = await getMe();
        await saveToken(refreshToken);
        setUser(me);
        return me;
      },
      /** Aunque el servidor falle, la sesión se borra de este dispositivo. */
      async signOut() {
        const saved = await loadToken();
        if (saved) await logoutUser(saved).catch(() => {});
        setTokens(null);
        await saveToken(null);
        setUser(null);
      },
    }),
    [user, ready]
  );

  return <SessionContext value={value}>{children}</SessionContext>;
}
