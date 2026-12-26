// Abre el prototipo en el móvil: node prototipos/mapa-web/servir.mjs
// Solo lectura y solo esta carpeta. La ve cualquiera de tu misma wifi mientras esté en marcha (Ctrl+C para cerrar).
import http from 'node:http';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

const carpeta = import.meta.dirname, puerto = 4173;
const tipos = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8', '.webp': 'image/webp', '.svg': 'image/svg+xml' };
const redes = Object.entries(os.networkInterfaces()).flatMap(([nombre, ips]) => ips.filter((i) => i.family === 'IPv4' && !i.internal).map((i) => ({ nombre, ip: i.address })));
const ip = (redes.find((r) => /wi-?fi|wlan/i.test(r.nombre)) || redes.find((r) => r.ip.startsWith('192.168.')))?.ip;
if (!ip) { console.error('No encuentro la wifi. ¿Está conectada?'); process.exit(1); }

http.createServer((pide, responde) => {
  let archivo;
  try { archivo = path.resolve(carpeta, '.' + decodeURIComponent(new URL(pide.url, 'http://x').pathname)); } catch { archivo = ''; }
  if (archivo === carpeta) archivo = path.join(carpeta, 'index.html');
  const tipo = tipos[path.extname(archivo)];
  if (pide.method !== 'GET' || !tipo || !archivo.startsWith(carpeta + path.sep) || !fs.existsSync(archivo)) { responde.writeHead(404).end(); return; }
  responde.writeHead(200, { 'Content-Type': tipo, 'Cache-Control': 'no-cache', 'X-Content-Type-Options': 'nosniff' });
  fs.createReadStream(archivo).pipe(responde);
}).listen(puerto, ip, () => console.log(`Abre en el móvil: http://${ip}:${puerto}`));
