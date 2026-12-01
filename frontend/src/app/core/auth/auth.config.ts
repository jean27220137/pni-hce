import { AuthConfig } from 'angular-oauth2-oidc';

const isProd = window.location.hostname !== 'localhost';
const kcIssuer = isProd
  ? 'https://keycloak.orangesmoke-13750eaa.brazilsouth.azurecontainerapps.io/realms/pni-hce'
  : 'http://localhost:8180/realms/pni-hce';

export const authConfig: AuthConfig = {
  issuer: kcIssuer,
  redirectUri: window.location.origin,
  clientId: 'pnihce-portal',
  responseType: 'code',
  scope: 'openid roles-pni',
  showDebugInformation: false,
  requireHttps: isProd,
  strictDiscoveryDocumentValidation: false
};
