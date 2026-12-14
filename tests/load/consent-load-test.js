/**
 * Test de carga Consent — consulta y registro (CONS-RNF-01)
 * Threshold: p95 consulta < 100ms, p95 registro < 150ms, error < 1%
 *
 * Uso local:
 *   k6 run tests/load/consent-load-test.js
 *   k6 run --env SCENARIO=stress tests/load/consent-load-test.js
 *
 * Uso Azure:
 *   k6 run --env PROFILE=prod \
 *           --env CONSENT_URL=https://consent.pnihce.xyz \
 *           --env KC_URL=https://auth.pnihce.xyz \
 *           --env KC_USER=medico-prod --env KC_PASS=<pass> \
 *           tests/load/consent-load-test.js
 */
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';
import { SharedArray } from 'k6/data';
import { config, buildScenario, resultFile } from './lib/config.js';
import { obtenerToken, renovarSiExpira, headersAuth } from './lib/auth.js';

const errorRate       = new Rate('error_rate');
const latencyConsulta = new Trend('latency_consulta_ms', true);
const latencyRegistro = new Trend('latency_registro_ms', true);

let csvDnis;
try {
  csvDnis = new SharedArray('dnis', function () {
    const data = open('./data/dnis.csv');
    return data.trim().split('\n').slice(1);
  });
} catch (_) {
  csvDnis = null;
}

const FALLBACK_DNIS = ['71234567', '45678901', '48900123'];

export const options = {
  scenarios: { main: buildScenario() },
  thresholds: {
    'latency_consulta_ms': ['p(95)<100'],
    'latency_registro_ms': ['p(95)<150'],
    'error_rate':          ['rate<0.01'],
  },
};

export function setup() {
  return { auth: obtenerToken() };
}

export default function (data) {
  data.auth = renovarSiExpira(data.auth);
  const headers = headersAuth(data.auth);

  const dnis = csvDnis && csvDnis.length > 0 ? csvDnis : FALLBACK_DNIS;
  const dni  = dnis[Math.floor(Math.random() * dnis.length)];

  // GET — consulta consentimiento
  const getRes = http.get(
    `${config.consentUrl}/api/v1/consent/pacientes/${dni}`,
    { headers, tags: { endpoint: 'consent_consultar' } },
  );
  const getOk = check(getRes, {
    'GET 200 o 404': r => r.status === 200 || r.status === 404,
  });
  errorRate.add(!getOk);
  latencyConsulta.add(getRes.timings.duration);

  // PUT — 1 de cada 5 iteraciones
  if (__ITER % 5 === 0) {
    const estado = Math.random() > 0.2 ? 'GRANTED' : 'REVOKED';
    const putRes = http.put(
      `${config.consentUrl}/api/v1/consent/pacientes/${dni}`,
      JSON.stringify({ estado, establecimientoOrigen: 'POSTA0001' }),
      { headers, tags: { endpoint: 'consent_registrar' } },
    );
    const putOk = check(putRes, {
      'PUT 200 o 201': r => r.status === 200 || r.status === 201,
    });
    errorRate.add(!putOk);
    latencyRegistro.add(putRes.timings.duration);
  }

  sleep(0.1);
}

export function handleSummary(data) {
  const { setup_data, ...resultado } = data;
  const base = resultFile('consent');
  return {
    [`${base}.json`]: JSON.stringify(resultado, null, 2),
    [`${base}.html`]: htmlReport(data),
  };
}

function htmlReport(data) {
  const p95c = data.metrics?.latency_consulta_ms?.values?.['p(95)'];
  const p95r = data.metrics?.latency_registro_ms?.values?.['p(95)'];
  return `<!DOCTYPE html><html><body>
<h1>Consent Load Test — ${__ENV.SCENARIO || 'load'}</h1>
<p>p95 consulta: ${p95c != null ? p95c.toFixed(1) : 'N/A'} ms</p>
<p>p95 registro: ${p95r != null ? p95r.toFixed(1) : 'N/A'} ms</p>
</body></html>`;
}
