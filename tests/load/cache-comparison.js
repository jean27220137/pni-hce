/**
 * Comparación de latencia cache-hit vs cache-miss en MPI.
 * - Grupo "hit":  repite el mismo DNI para garantizar respuesta desde Redis
 * - Grupo "miss": DNI aleatorio del CSV → muy probablemente miss
 *
 * Uso:
 *   k6 run tests/load/cache-comparison.js
 *   k6 run --env PROFILE=prod --env MPI_URL=... tests/load/cache-comparison.js
 */
import http from 'k6/http';
import { check, group, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';
import { SharedArray } from 'k6/data';
import { config, resultFile } from './lib/config.js';
import { obtenerToken, renovarSiExpira, headersAuth } from './lib/auth.js';

const errorRate  = new Rate('error_rate');
const latencyHit  = new Trend('cache_hit_p95_ms',  true);
const latencyMiss = new Trend('cache_miss_p95_ms', true);

// DNI fijo para garantizar hit después de la primera petición
const HIT_DNI = __ENV.HIT_DNI || '71234567';

let csvDnis;
try {
  csvDnis = new SharedArray('dnis', function () {
    const raw = open('./data/dnis.csv');
    return raw.trim().split('\n').slice(1);
  });
} catch (_) {
  csvDnis = null;
}

export const options = {
  scenarios: {
    cache_comparison: {
      executor: 'constant-vus',
      vus: 20,
      duration: '2m',
    },
  },
  thresholds: {
    'cache_hit_p95_ms':  ['p(95)<200'],
    'cache_miss_p95_ms': ['p(95)<500'],
    'error_rate':        ['rate<0.01'],
  },
};

export function setup() {
  return { auth: obtenerToken() };
}

export default function (data) {
  data.auth = renovarSiExpira(data.auth);
  const headers = headersAuth(data.auth);

  group('cache-hit', () => {
    const res = http.get(
      `${config.mpiUrl}/api/v1/mpi/pacientes/${HIT_DNI}/establecimientos`,
      { headers, tags: { grupo: 'hit' } },
    );
    const ok = check(res, { 'status 200': r => r.status === 200 });
    errorRate.add(!ok);
    if (res.status === 200) latencyHit.add(res.timings.duration);
  });

  group('cache-miss', () => {
    const dnis = csvDnis && csvDnis.length > 0 ? csvDnis : ['00000001'];
    const randomDni = dnis[Math.floor(Math.random() * dnis.length)];
    const res = http.get(
      `${config.mpiUrl}/api/v1/mpi/pacientes/${randomDni}/establecimientos`,
      { headers, tags: { grupo: 'miss' } },
    );
    const ok = check(res, { 'status 200': r => r.status === 200 });
    errorRate.add(!ok);
    if (res.status === 200) latencyMiss.add(res.timings.duration);
  });

  sleep(0.1);
}

export function handleSummary(data) {
  const { setup_data, ...resultado } = data;
  const base = resultFile('cache-comparison');
  const hitP95  = data.metrics?.cache_hit_p95_ms?.values?.['p(95)'];
  const missP95 = data.metrics?.cache_miss_p95_ms?.values?.['p(95)'];
  const ratio   = hitP95 && missP95 ? (missP95 / hitP95).toFixed(2) : 'N/A';

  const html = `<!DOCTYPE html><html><body>
<h1>Cache Comparison</h1>
<table border="1">
  <tr><th>Grupo</th><th>p95 (ms)</th></tr>
  <tr><td>Hit (Redis)</td><td>${hitP95 != null ? hitP95.toFixed(1) : 'N/A'}</td></tr>
  <tr><td>Miss (DB)</td><td>${missP95 != null ? missP95.toFixed(1) : 'N/A'}</td></tr>
  <tr><td>Ratio miss/hit</td><td>${ratio}×</td></tr>
</table>
</body></html>`;

  return {
    [`${base}.json`]: JSON.stringify(resultado, null, 2),
    [`${base}.html`]: html,
  };
}
