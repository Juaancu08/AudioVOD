// Sirve por la red de casa el directo descargado, para verlo en la tele con VLC o Kodi.
// Solo entrega ese archivo (en /v.mp4) y admite saltos de posición.
//   node herramientas\servir_video.js            → busca twitch_*.mp4 en Descargas
//   node herramientas\servir_video.js "C:\ruta\al\video.mp4"
const http = require('http');
const fs = require('fs');
const path = require('path');
const os = require('os');

const PUERTO = 8899;
let ruta = process.argv[2];
if (!ruta) {
  const dir = path.join(os.homedir(), 'Downloads');
  const candidatos = fs.readdirSync(dir).filter(f => /^twitch_.*\.mp4$/i.test(f))
    .map(f => path.join(dir, f)).sort((a, b) => fs.statSync(b).mtimeMs - fs.statSync(a).mtimeMs);
  ruta = candidatos[0];
}
if (!ruta || !fs.existsSync(ruta)) { console.error('No encuentro el vídeo.'); process.exit(1); }
const total = fs.statSync(ruta).size;

http.createServer((req, res) => {
  const quien = (req.socket.remoteAddress || '').replace('::ffff:', '');
  if (!req.url.startsWith('/v.mp4')) { res.writeHead(404); return res.end(); }
  const m = /bytes=(\d*)-(\d*)/.exec(req.headers.range || '');
  let ini = 0, fin = total - 1, codigo = 200;
  if (m) {
    codigo = 206;
    if (m[1] === '') ini = Math.max(0, total - Number(m[2]));
    else { ini = Number(m[1]); if (m[2]) fin = Math.min(fin, Number(m[2])); }
  }
  if (ini > fin || ini >= total) { res.writeHead(416, { 'Content-Range': `bytes */${total}` }); return res.end(); }
  const cab = { 'Content-Type': 'video/mp4', 'Accept-Ranges': 'bytes', 'Content-Length': fin - ini + 1 };
  if (codigo === 206) cab['Content-Range'] = `bytes ${ini}-${fin}/${total}`;
  res.writeHead(codigo, cab);
  console.log(new Date().toLocaleTimeString('es-ES'), quien, req.method, codigo, `${(ini / 2 ** 30).toFixed(2)} GB →`);
  if (req.method === 'HEAD') return res.end();
  fs.createReadStream(ruta, { start: ini, end: fin }).on('error', () => res.destroy()).pipe(res);
}).listen(PUERTO, '0.0.0.0', () => {
  const ips = Object.values(os.networkInterfaces()).flat()
    .filter(i => i && i.family === 'IPv4' && !i.internal).map(i => i.address);
  console.log('Sirviendo:', path.basename(ruta).replace(/[^\x20-\x7e]/g, '?'), `(${(total / 2 ** 30).toFixed(1)} GB)`);
  for (const ip of ips) console.log(`DIRECCION http://${ip}:${PUERTO}/v.mp4`);
});
