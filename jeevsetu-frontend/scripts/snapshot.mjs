// Makes public/snapshot.json: the helplines and vet clinics as the API gives them today.
// The app shows this copy when a guest opens Helplines or Vet clinics while the free server is asleep
// (api.js, savedCopy), and the service worker keeps it for use with no internet.
// Run it after the sample helplines or clinics change:   npm run snapshot
// (API = where the API runs; default is the local one)
import { writeFileSync } from 'node:fs';

const API = process.env.API || 'http://localhost:8086';
const paths = ['/helplines', '/clinics'];
const out = {};
for (const path of paths) {
  const res = await fetch(API + '/api' + path);
  if (!res.ok) throw new Error(path + ' answered ' + res.status);
  out[path] = await res.json();
}
writeFileSync(new URL('../public/snapshot.json', import.meta.url), JSON.stringify(out) + '\n');
console.log('snapshot.json:', paths.map((p) => `${p} ${out[p].length} rows`).join(', '));
