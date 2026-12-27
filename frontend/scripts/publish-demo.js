// Qué es: compila la demo web y la sube a Cloudflare Pages (https://globalest.pages.dev).
// Uso: npm run demo:publish        compila y publica
//      npm run demo:build          solo compila, en dist/
/* global __dirname */
const { spawnSync } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const dist = path.join(root, 'dist');

function run(command, args, options) {
  const { status, error } = spawnSync(command, args, { stdio: 'inherit', ...options });
  if (error) throw error;
  if (status !== 0) process.exit(status ?? 1);
}

function listFiles(dir) {
  return fs
    .readdirSync(dir, { recursive: true, withFileTypes: true })
    .filter((entry) => entry.isFile())
    .map((entry) => path.join(entry.parentPath, entry.name));
}

// Pages no sube carpetas llamadas node_modules y Expo deja ahí las fuentes: sin este cambio de nombre,
// la web sale sin tipografía ni iconos.
function renameNodeModules() {
  fs.renameSync(path.join(dist, 'assets/node_modules'), path.join(dist, 'assets/vendor'));
  let changed = 0;
  for (const file of listFiles(dist).filter((name) => /\.(js|html|css)$/.test(name))) {
    const before = fs.readFileSync(file, 'utf8');
    const after = before.replaceAll('assets/node_modules/', 'assets/vendor/');
    if (after !== before) {
      fs.writeFileSync(file, after);
      changed += 1;
    }
  }
  if (changed === 0) {
    throw new Error('Ningún archivo apunta a assets/node_modules: Expo ha cambiado la salida. No se publica.');
  }
}

// --clear: sin él, Metro puede reutilizar código compilado sin el modo demo.
run(process.execPath, [require.resolve('expo/bin/cli'), 'export', '--platform', 'web', '--clear'], {
  cwd: root,
  env: { ...process.env, EXPO_PUBLIC_DEMO_MODE: 'true' },
});
renameNodeModules();

if (!process.argv.includes('--build-only')) {
  // Desde dist/ y no desde frontend/: así no se sube functions/, que solo sirve con un backend.
  // En Windows npx es un .cmd y necesita shell; la orden es fija, no lleva datos de fuera.
  run('npx --yes wrangler@4 pages deploy . --project-name globalest --branch main', [], { cwd: dist, shell: true });
}
