/**
 * Autenticación Keycloak para pruebas k6.
 * Usa el flujo Resource Owner Password Credentials (password grant).
 * El token se renueva automáticamente antes de su expiración.
 */
import http from 'k6/http';
import { config } from './config.js';

/** Obtiene un access token desde Keycloak. Llamar en setup(). */
export function obtenerToken() {
  const tokenUrl = `${config.kcUrl}/realms/${config.kcRealm}/protocol/openid-connect/token`;
  const res = http.post(tokenUrl, {
    grant_type:    'password',
    client_id:     config.kcClient,
    username:      config.kcUser,
    password:      config.kcPass,
  });

  if (res.status !== 200) {
    throw new Error(`No se pudo obtener token: ${res.status} ${res.body}`);
  }

  const body       = JSON.parse(res.body);
  const expiresAt  = Date.now() + (body.expires_in - 30) * 1000; // 30 s de margen

  return {
    accessToken: body.access_token,
    expiresAt,
  };
}

/**
 * Renueva el token si está por expirar.
 * Usar dentro del default function():
 *   let auth = data.auth;
 *   auth = renovarSiExpira(auth);
 */
export function renovarSiExpira(auth) {
  if (Date.now() >= auth.expiresAt) {
    return obtenerToken();
  }
  return auth;
}

/** Cabeceras HTTP con Bearer token. */
export function headersAuth(auth) {
  return {
    'Authorization': `Bearer ${auth.accessToken}`,
    'Content-Type':  'application/json',
  };
}
