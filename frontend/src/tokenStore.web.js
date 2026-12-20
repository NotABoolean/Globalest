// En la web, la sesión vive en sessionStorage: aguanta al recargar y se borra al cerrar la pestaña.
const KEY = 'globalest.refresh';

export const loadToken = async () => window.sessionStorage.getItem(KEY);
export const saveToken = async (token) => {
  if (token) window.sessionStorage.setItem(KEY, token);
  else window.sessionStorage.removeItem(KEY);
};
