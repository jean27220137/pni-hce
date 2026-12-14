import { AuthConfig } from 'angular-oauth2-oidc';

function kcIssuer(): string {
  const h = window.location.hostname;
  if (h === 'localhost' || h === '127.0.0.1') {
    return 'http://localhost:8180/realms/pni-hce';
  }
  if (h.endsWith('pnihce.online')) {
    return 'https://auth.pnihce.online/realms/pni-hce';
  }
  // workers.dev fallback or Azure Static Web Apps direct access
  return 'https://keycloak.orangesmoke-13750eaa.brazilsouth.azurecontainerapps.io/realms/pni-hce';
}

const isLocalhost = window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1';

export const authConfig: AuthConfig = {
  issuer: kcIssuer(),
  redirectUri: window.location.origin,
  clientId: 'pnihce-portal',
  responseType: 'code',
  scope: 'openid roles-pni',
  showDebugInformation: false,
  requireHttps: !isLocalhost,
  strictDiscoveryDocumentValidation: false
};
