import { execFileSync } from 'node:child_process';

const url = new URL(process.env.BACKEND_URL);
if (url.protocol !== 'https:' || url.href !== url.origin + '/') {
  throw new Error('BACKEND_URL muss eine HTTPS-Adresse ohne Pfad sein.');
}
execFileSync(process.execPath, [
  'node_modules/@angular/cli/bin/ng.js', 'build', '--configuration', 'production,pages',
  '--base-href', '/m324-grade-cpmpass/', '--define', 'API_ORIGIN=' + JSON.stringify(url.origin),
], { stdio: 'inherit' });
