/**
 * Test de carga Gateway — flujo completo MPI + FHIR (GW-RNF-01)
 * Threshold: p95 < 2000ms, error < 1%
 *
 * Uso local:
 *   k6 run tests/load/historia-load-test.js
 *   k6 run --env SCENARIO=stress tests/load/historia-load-test.js
 *
 * Uso Azure:
 *   k6 run --env PROFILE=prod \
 *           --env GATEWAY_URL=https://gateway.pnihce.xyz \
 *           --env KC_URL=https://auth.pnihce.xyz \
 *           --env KC_USER=medico-prod --env KC_PASS=<pass> \
 *           tests/load/historia-load-test.js
 */
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';
import { SharedArray } from 'k6/data';
import { config, buildScenario, resultFile } from './lib/config.js';
import { obtenerToken, renovarSiExpira, headersAuth } from './lib/auth.js';

const errorRate       = new Rate('error_rate');
const latencyHistoria = new Trend('latency_historia_ms', true);

let csvDnis;
try {
  csvDnis = new SharedArray('dnis', function () {
    const data = open('./data/dnis.csv');
    return data.trim().split('\n').slice(1);
  });
} catch (_) {
  csvDnis = null;
}

const FALLBACK_DNIS = ['71234567', '45678901'];

export const options = {
  scenarios: { main: buildScenario() },
  thresholds: {
    'latency_historia_ms': ['p(95)<2000'],
    'error_rate':          ['rate<0.01'],
    'http_req_duration':   ['p(95)<2000'],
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
    `${config.gatewayUrl}/api/v1/pacientes/${dni}/historia`,
    { headers: headersAuth(data.auth), tags: { endpoint: 'gateway_historia' } },
  );

  const ok = check(res, {
    'status 200': r => r.status === 200,
    'tiene dni':  r => {
      try { return JSON.parse(r.body).dni === dni; }
      catch { return false; }
    },
  });
  errorRate.add(!ok);
  if (res.status === 200) latencyHistoria.add(res.timings.duration);

  sleep(0.2);
}

export function handleSummary(data) {
  const { setup_data, ...resultado } = data;
  const base = resultFile('historia');
  return {
    [`${base}.json`]: JSON.stringify(resultado, null, 2),
    [`${base}.html`]: htmlReport(data),
  };
}

function htmlReport(data) {
  const p95 = data.metrics?.http_req_duration?.values?.['p(95)'];
  const err  = data.metrics?.error_rate?.values?.rate;
  return `<!DOCTYPE html><html><body>
<h1>Historia Load Test — ${__ENV.SCENARIO || 'load'}</h1>
<p>p95: ${p95 != null ? p95.toFixed(1) : 'N/A'} ms · errors: ${err != null ? err.toFixed(4) : 'N/A'}</p>
</body></html>`;
}
