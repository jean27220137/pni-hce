/**
 * Configuración de perfiles dev/prod para las pruebas k6.
 * Uso:
 *   k6 run --env PROFILE=prod --env KC_PASS=xxxx tests/load/mpi-load-test.js
 */

const PROFILE = __ENV.PROFILE || 'dev';

const PROFILES = {
  dev: {
    mpiUrl:     __ENV.MPI_URL     || 'http://localhost:8081',
    consentUrl: __ENV.CONSENT_URL || 'http://localhost:8083',
    gatewayUrl: __ENV.GATEWAY_URL || 'http://localhost:8080',
    kcUrl:      __ENV.KC_URL      || 'http://localhost:8180',
    kcRealm:    'pni-hce',
    kcClient:   'pnihce-portal',
    kcUser:     __ENV.KC_USER     || 'dr.perez',
    kcPass:     __ENV.KC_PASS     || 'medico123',
  },
  prod: {
    mpiUrl:     __ENV.MPI_URL     || 'https://api.pnihce.online',
    consentUrl: __ENV.CONSENT_URL || 'https://api.pnihce.online',
    gatewayUrl: __ENV.GATEWAY_URL || 'https://api.pnihce.online',
    kcUrl:      __ENV.KC_URL      || 'https://auth.pnihce.online',
    kcRealm:    'pni-hce',
    kcClient:   'pnihce-portal',
    kcUser:     __ENV.KC_USER,
    kcPass:     __ENV.KC_PASS,
  },
};

export const config = PROFILES[PROFILE];

/**
 * Construye el objeto de opciones de escenario según __ENV.SCENARIO.
 * Escenarios disponibles: load (default), stress, spike.
 */
export function buildScenario() {
  const scenario = __ENV.SCENARIO || 'load';
  const scenarios = {
    load: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '30s', target: 10  },
        { duration: '4m',  target: 50  },
        { duration: '30s', target: 0   },
      ],
    },
    stress: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '1m',  target: 50  },
        { duration: '2m',  target: 150 },
        { duration: '2m',  target: 300 },
        { duration: '1m',  target: 0   },
      ],
    },
    spike: {
      executor: 'ramping-vus',
      startVUs: 10,
      stages: [
        { duration: '10s', target: 200 },
        { duration: '40s', target: 200 },
        { duration: '10s', target: 10  },
      ],
    },
  };
  return scenarios[scenario] || scenarios.load;
}

/** Genera un nombre de archivo de resultado basado en script, escenario y fecha. */
export function resultFile(scriptName) {
  const scenario = __ENV.SCENARIO || 'load';
  const date     = new Date().toISOString().slice(0, 10);
  return `tests/load/results/${scriptName}-${scenario}-${date}`;
}
