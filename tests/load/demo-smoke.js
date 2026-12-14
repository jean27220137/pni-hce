import { check, sleep } from 'k6';
import http from 'k6/http';

import { headersAuth, obtenerToken, renovarSiExpira } from './lib/auth.js';
import { config } from './lib/config.js';

const dni = __ENV.DEMO_DNI || '71234567';
const rutas = [
  {
    nombre: 'mpi',
    path: '/mpi/pacientes/' + dni + '/establecimientos',
    valida: datos => datos.establecimientos?.length === 2,
  },
  {
    nombre: 'consent',
    path: '/consent/pacientes/' + dni,
    valida: datos => datos.estado === 'GRANTED',
  },
  {
    nombre: 'historia',
    path: '/pacientes/' + dni + '/historia',
    valida: datos => datos.establecimientos?.length === 2
      && datos.establecimientos.every(sede => sede.disponible && sede.firma?.valida),
  },
];

export const options = {
  vus: Number(__ENV.DEMO_VUS || 3),
  duration: __ENV.DEMO_DURATION || '20s',
  summaryTrendStats: ['avg', 'med', 'p(95)', 'max', 'count'],
  thresholds: {
    http_req_failed: ['rate==0'],
    'checks{endpoint:mpi}': ['rate==1'],
    'checks{endpoint:consent}': ['rate==1'],
    'checks{endpoint:historia}': ['rate==1'],
    'http_req_duration{endpoint:mpi}': ['p(95)<200'],
    'http_req_duration{endpoint:consent}': ['p(95)<100'],
    'http_req_duration{endpoint:historia}': ['p(95)<2000'],
  },
};

export function setup() {
  return { auth: obtenerToken() };
}

export default function (data) {
  data.auth = renovarSiExpira(data.auth);
  for (const ruta of rutas) {
    const tags = { endpoint: ruta.nombre };
    const respuesta = http.get(config.gatewayUrl + '/api/v1' + ruta.path, {
      headers: headersAuth(data.auth),
      tags,
    });
    check(respuesta, {
      'contenido esperado del caso de demo': r => {
        if (r.status !== 200) return false;
        try {
          return ruta.valida(r.json());
        } catch (_) {
          return false;
        }
      },
    }, tags);
  }
  sleep(1);
}

export function handleSummary(data) {
  const { setup_data, ...resultado } = data;
  const destino = __ENV.DEMO_SUMMARY || 'tests/load/results/demo-smoke.json';
  return { [destino]: JSON.stringify(resultado, null, 2) };
}
