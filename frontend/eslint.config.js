// Revisa el código en busca de errores: npx eslint .
const { defineConfig } = require('eslint/config');
const expoConfig = require('eslint-config-expo/flat');

module.exports = defineConfig([
  expoConfig,
  { ignores: ['dist/*', '.expo/*'] },
  {
    // TypeScript no revisa los .js, así que uno nuevo se colaría sin tipos y sin que nadie avisara.
    files: ['src/**/*.{js,jsx}'],
    ignores: ['**/__tests__/**'],
    rules: {
      'no-restricted-syntax': ['error', { selector: 'Program', message: 'En src/ el código va en .ts o .tsx.' }],
    },
  },
  {
    // Jest pone estas funciones a disposición de las pruebas sin tener que importarlas.
    files: ['**/__tests__/**'],
    languageOptions: {
      globals: {
        jest: 'readonly',
        test: 'readonly',
        describe: 'readonly',
        it: 'readonly',
        expect: 'readonly',
        beforeEach: 'readonly',
        afterEach: 'readonly',
        beforeAll: 'readonly',
        afterAll: 'readonly',
      },
    },
  },
]);
