// Revisa el código en busca de errores: npx expo lint
const { defineConfig } = require('eslint/config');
const expoConfig = require('eslint-config-expo/flat');

module.exports = defineConfig([
  expoConfig,
  { ignores: ['dist/*'] },
  {
    // Jest pone estas funciones a disposición de las pruebas sin tener que importarlas.
    files: ['**/__tests__/**'],
    languageOptions: {
      globals: { jest: 'readonly', test: 'readonly', expect: 'readonly', beforeEach: 'readonly' },
    },
  },
]);
