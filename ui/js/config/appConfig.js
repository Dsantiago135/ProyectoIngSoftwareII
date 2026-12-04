/** Configuración central de la interfaz y del API Gateway. */
const apiBaseUrl = document.querySelector('meta[name="api-base-url"]')?.content || 'http://localhost:8081';

export const appConfig = Object.freeze({
  apiBaseUrl,
  sessionKey: 'saberpro.session',
  keycloak: {
    clientId: 'security',
    tokenUrl: `${apiBaseUrl}/auth/realms/SaberPro/protocol/openid-connect/token`
  },
  defaultPageSize: 10,
  auditPageSize: 20
});