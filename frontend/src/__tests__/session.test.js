function setupSession({ os = 'android', api = {}, token = {}, demoSignedOut = false } = {}) {
  jest.resetModules();
  require('react-native').Platform.OS = os;

  const apiMock = {
    DEMO_MODE: false,
    getMe: jest.fn(async () => ({ id: 'u1', username: 'ana', role: 'TRAVELER' })),
    listenTokens: jest.fn(),
    loginUser: jest.fn(async () => ({ accessToken: 'a1', refreshToken: 'r1' })),
    logoutUser: jest.fn(async () => null),
    refreshTokens: jest.fn(async () => ({ accessToken: 'a2', refreshToken: 'r2' })),
    setTokens: jest.fn(),
    ...api,
  };
  const tokenMock = {
    loadToken: jest.fn(async () => null),
    saveToken: jest.fn(async () => {}),
    onSessionChangeElsewhere: jest.fn(() => () => {}),
    ...token,
  };
  const cacheMock = { clearTourCache: jest.fn() };

  jest.doMock('../api', () => apiMock);
  jest.doMock('../tokenStore', () => tokenMock);
  jest.doMock('../tourCache', () => cacheMock);
  jest.doMock('../demo/demoApi', () => ({ isDemoSignedOut: () => demoSignedOut }));

  const React = require('react');
  const { createRoot } = require('test-renderer');
  const { SessionProvider, useSession } = require('../session');

  return { React, createRoot, SessionProvider, useSession, apiMock, tokenMock, cacheMock };
}

describe('SessionProvider', () => {
  let prevActEnv;
  let roots;

  beforeEach(() => {
    prevActEnv = globalThis.IS_REACT_ACT_ENVIRONMENT;
    globalThis.IS_REACT_ACT_ENVIRONMENT = true;
    roots = [];
  });

  afterEach(async () => {
    for (const { root, act } of roots) {
      await act(async () => {
        root.unmount();
      });
    }
    globalThis.IS_REACT_ACT_ENVIRONMENT = prevActEnv;
    jest.dontMock('../api');
    jest.dontMock('../tokenStore');
    jest.dontMock('../tourCache');
    jest.dontMock('../demo/demoApi');
    jest.resetModules();
  });

  async function mount(ctx) {
    let session;
    function Probe() {
      session = ctx.useSession();
      return null;
    }
    const root = ctx.createRoot();
    roots.push({ root, act: ctx.React.act });
    await ctx.React.act(async () => {
      root.render(ctx.React.createElement(ctx.SessionProvider, null, ctx.React.createElement(Probe)));
    });
    return () => session;
  }

  test('arranque sin token guardado deja ready en true, user en null y limpia tokens', async () => {
    const ctx = setupSession({ token: { loadToken: jest.fn(async () => null) } });
    const getSession = await mount(ctx);

    expect(getSession().ready).toBe(true);
    expect(getSession().user).toBeNull();
    expect(ctx.apiMock.setTokens).toHaveBeenCalledWith(null);
    expect(ctx.apiMock.refreshTokens).not.toHaveBeenCalled();
  });

  test('arranque con token guardado renueva, carga el perfil y deja ready en true', async () => {
    const me = { id: 'u1', username: 'lucia', role: 'TRAVELER' };
    const ctx = setupSession({
      token: { loadToken: jest.fn(async () => 'r1') },
      api: { getMe: jest.fn(async () => me) },
    });
    const getSession = await mount(ctx);

    expect(ctx.apiMock.refreshTokens).toHaveBeenCalledWith('r1');
    expect(ctx.apiMock.getMe).toHaveBeenCalledTimes(1);
    expect(getSession().user).toEqual(me);
    expect(getSession().ready).toBe(true);
  });

  test('signIn limpia tokens y relanza si getMe falla (y en web además llama a logoutUser)', async () => {
    const meError = new Error('perfil roto');
    // En React 19, si el callback async de act() rechaza directamente, el rechazo se propaga antes
    // de completar el bloque catch interno; capturamos dentro de act() y comprobamos después.
    const mobile = setupSession({
      os: 'android',
      api: { getMe: jest.fn(async () => { throw meError; }) },
    });
    const getMobile = await mount(mobile);

    let mobileErr;
    await mobile.React.act(async () => {
      try {
        await getMobile().signIn('ana', 'secreto1');
      } catch (err) {
        mobileErr = err;
      }
    });

    expect(mobileErr).toBe(meError);
    expect(mobile.apiMock.setTokens).toHaveBeenLastCalledWith(null);
    expect(mobile.tokenMock.saveToken).toHaveBeenCalledWith(null);
    expect(mobile.apiMock.logoutUser).not.toHaveBeenCalled();
    expect(getMobile().user).toBeNull();

    const web = setupSession({
      os: 'web',
      api: {
        getMe: jest.fn(async () => { throw meError; }),
        logoutUser: jest.fn(async () => { throw new Error('logout fallo'); }),
      },
    });
    const getWeb = await mount(web);

    let webErr;
    await web.React.act(async () => {
      try {
        await getWeb().signIn('ana', 'secreto1');
      } catch (err) {
        webErr = err;
      }
    });

    expect(webErr).toBe(meError);
    expect(web.apiMock.setTokens).toHaveBeenLastCalledWith(null);
    expect(web.tokenMock.saveToken).toHaveBeenCalledWith(null);
    expect(web.apiMock.logoutUser).toHaveBeenCalledTimes(1);
    expect(getWeb().user).toBeNull();
  });

  test('signOut en móvil limpia la sesión local aunque logoutUser falle', async () => {
    const ctx = setupSession({
      os: 'android',
      token: { loadToken: jest.fn(async () => 'r1') },
      api: { logoutUser: jest.fn(async () => { throw new Error('sin red'); }) },
    });
    const getSession = await mount(ctx);
    expect(getSession().user).not.toBeNull();

    await ctx.React.act(async () => {
      await getSession().signOut();
    });

    expect(ctx.apiMock.setTokens).toHaveBeenCalledWith(null);
    expect(ctx.tokenMock.saveToken).toHaveBeenCalledWith(null);
    expect(ctx.cacheMock.clearTourCache).toHaveBeenCalledTimes(1);
    expect(getSession().user).toBeNull();
  });

  test('signOut en web llama a logoutUser aunque falte token y si falla no limpia la sesión', async () => {
    const logoutError = new Error('backend caído');
    const me = { id: 'u1', username: 'ana', role: 'TRAVELER' };
    const ctx = setupSession({
      os: 'web',
      token: { loadToken: jest.fn(async () => null) },
      api: {
        getMe: jest.fn(async () => me),
        logoutUser: jest.fn(async () => { throw logoutError; }),
      },
    });
    const getSession = await mount(ctx);

    await ctx.React.act(async () => {
      await getSession().signIn('ana', 'secreto1');
    });
    expect(getSession().user).toEqual(me);
    ctx.apiMock.setTokens.mockClear();
    ctx.tokenMock.saveToken.mockClear();

    await expect(
      ctx.React.act(async () => {
        await getSession().signOut();
      }),
    ).rejects.toBe(logoutError);

    expect(ctx.apiMock.logoutUser).toHaveBeenCalledTimes(1);
    expect(ctx.apiMock.setTokens).not.toHaveBeenCalledWith(null);
    expect(ctx.tokenMock.saveToken).not.toHaveBeenCalledWith(null);
    expect(ctx.cacheMock.clearTourCache).not.toHaveBeenCalled();
    expect(getSession().user).toEqual(me);
  });

  test('useSession fuera de SessionProvider lanza un error mencionando SessionProvider', () => {
    const ctx = setupSession();
    function Orphan() {
      ctx.useSession();
      return null;
    }
    const root = ctx.createRoot();
    roots.push({ root, act: ctx.React.act });
    const consoleError = jest.spyOn(console, 'error').mockImplementation(() => {});
    try {
      expect(() => {
        ctx.React.act(() => {
          root.render(ctx.React.createElement(Orphan));
        });
      }).toThrow(/SessionProvider/);
    } finally {
      consoleError.mockRestore();
    }
  });
});
