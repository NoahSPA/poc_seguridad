const backend = URL.parse(process.env.UNIJUD_BACKEND_URL || 'https://127.0.0.1:8443');
if (!backend || backend.protocol !== 'https:' || backend.username || backend.password ||
    backend.pathname !== '/' || backend.search || backend.hash) {
  throw new Error('UNIJUD_BACKEND_URL debe ser un origen HTTPS de la PoC.');
}

// La excepción de certificado se limita a los backends autofirmados de desarrollo.
const local = ['127.0.0.1', 'localhost', '[::1]'].includes(backend.hostname);
const compose = process.env.UNIJUD_PROXY_COMPOSE === '1' && backend.origin === 'https://app:8443';
export default { '/api/**': { target: backend.origin, secure: !(local || compose), changeOrigin: true } };
