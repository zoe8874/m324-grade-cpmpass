import { execFileSync } from 'node:child_process';

const origin = process.env.BACKEND_URL?.trim();
if (!origin || !URL.canParse(origin)) {
  console.error('::error::BACKEND_URL fehlt oder ist ungültig. Unter Settings > Secrets and variables > Actions > Variables als Repository-Variable setzen.');
  process.exit(1);
}
const url = new URL(origin);
if (url.protocol !== 'https:' || url.href !== url.origin + '/') {
  throw new Error('BACKEND_URL muss eine HTTPS-Adresse ohne Pfad sein.');
}
execFileSync(process.execPath, [
  'node_modules/@angular/cli/bin/ng.js', 'build', '--configuration', 'production,pages',
  '--base-href', '/m324-grade-cpmpass/', '--define', 'API_ORIGIN=' + JSON.stringify(url.origin),
], { stdio: 'inherit' });
