/**
 * Test de carga MPI — MPI-RNF-01
 * Thresholds: p95 < 200ms (caché), p95 < 500ms (db), error < 1%
 *
 * Uso local (dev):
 *   k6 run tests/load/mpi-load-test.js
 *   k6 run --env SCENARIO=stress tests/load/mpi-load-test.js
 *
 * Uso Azure:
 *   k6 run --env PROFILE=prod \
 *           --env MPI_URL=https://mpi.pnihce.xyz \
 *           --env KC_URL=https://auth.pnihce.xyz \
 *           --env KC_USER=medico-prod --env KC_PASS=<pass> \
 *           --env SCENARIO=load \
 *           tests/load/mpi-load-test.js
 */
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';
import { SharedArray } from 'k6/data';
import { config, buildScenario, resultFile } from './lib/config.js';
import { obtenerToken, renovarSiExpira, headersAuth } from './lib/auth.js';

const errorRate    = new Rate('error_rate');
const latencyDb    = new Trend('latency_db_ms',    true);
const latencyCache = new Trend('latency_cache_ms', true);

// Cargar DNIs del CSV generado por LoadDataRunner (si existe)
let csvDnis;
try {
  csvDnis = new SharedArray('dnis', function () {
    const data = open('./data/dnis.csv');
    return data.trim().split('\n').slice(1); // saltar cabecera
  });
} catch (_) {
  csvDnis = null;
}

const FALLBACK_DNIS = [
  '00000001', '00000002', '00000003',
  '40000001', '40000002',
  '70000001', '71234567',
];

export const options = {
  scenarios: { main: buildScenario() },
  thresholds: {
    'latency_cache_ms': ['p(95)<200'],
    'latency_db_ms':    ['p(95)<500'],
    'error_rate':       ['rate<0.01'],
    'http_req_duration':['p(95)<500'],
  },
};

export function setup() {
  return { auth: obtenerToken() };
}

export default function (data) {
  data.auth = renovarSiExpira(data.auth);

  const dnis = csvDnis && csvDnis.length > 0 ? csvDnis : FALLBACK_DNIS;
  const dni  = dnis[Math.floor(Math.random() * dnis.length)];

  const res = http.get(
    `${config.mpiUrl}/api/v1/mpi/pacientes/${dni}/establecimientos`,
    { headers: headersAuth(data.auth), tags: { endpoint: 'mpi_buscar' } },
  );

  const ok = check(res, {
    'status 200': r => r.status === 200,
    'tiene establecimientos': r => {
      try { return Array.isArray(JSON.parse(r.body).establecimientos); }
      catch { return false; }
    },
  });
  errorRate.add(!ok);

  if (res.status === 200) {
    try {
      const fuente = JSON.parse(res.body).fuente;
      if (fuente === 'cache') {
        latencyCache.add(res.timings.duration);
      } else {
        latencyDb.add(res.timings.duration);
      }
    } catch (_) {}
  }

  sleep(0.1);
}

export function handleSummary(data) {
  const { setup_data, ...resultado } = data;
  const base = resultFile('mpi');
  return {
    [`${base}.json`]: JSON.stringify(resultado, null, 2),
    [`${base}.html`]: htmlReport(data),
  };
}

function htmlReport(data) {
  const p95 = ms => {
    const v = data.metrics?.http_req_duration?.values?.['p(95)'];
    return v != null ? v.toFixed(1) : 'N/A';
  };
  return `<!DOCTYPE html><html><body>
<h1>MPI Load Test — ${__ENV.SCENARIO || 'load'}</h1>
<p>p95: ${p95()} ms · errors: ${data.metrics?.error_rate?.values?.rate?.toFixed(4) ?? 'N/A'}</p>
</body></html>`;
}
