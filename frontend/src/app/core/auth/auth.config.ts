import { AuthConfig } from 'angular-oauth2-oidc';

export const authConfig: AuthConfig = {
  issuer: 'http://localhost:8180/realms/pni-hce',
  redirectUri: window.location.origin,
  clientId: 'pnihce-portal',
  responseType: 'code',
  scope: 'openid profile email',
  showDebugInformation: false,
  requireHttps: false,                // en producción: true
  strictDiscoveryDocumentValidation: false
};
