import { AuthConfig } from 'angular-oauth2-oidc';

// El issuer es SIEMPRE el Azure Keycloak URL — no cambia con el dominio del portal.
// Esto preserva la validación JWT de los microservicios (iss claim = Azure URL).
// auth.pnihce.online es solo un proxy de acceso, no el OIDC issuer.
const KC_AZURE = 'https://keycloak.orangesmoke-13750eaa.brazilsouth.azurecontainerapps.io/realms/pni-hce';
const KC_LOCAL = 'http://localhost:8180/realms/pni-hce';

const isLocalhost = window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1';

export const authConfig: AuthConfig = {
  issuer: isLocalhost ? KC_LOCAL : KC_AZURE,
  redirectUri: window.location.origin,
  clientId: 'pnihce-portal',
  responseType: 'code',
  scope: 'openid roles-pni',
  showDebugInformation: false,
  requireHttps: !isLocalhost,
  strictDiscoveryDocumentValidation: false
};
