---
name: unijud-identity-api
description: Implementa o revisa identidad, sesiones, seguridad HTTP, Angular, DTOs y APIs de la PoC; pilares A, C, D y H.
---

# unijud-identity-api

## Reglas compartidas
Lee las instrucciones AGENTS.md aplicables y, desde la raíz, SECURITY.md, docs/BASES-CONCURSO.md y docs/IMPLEMENTATION-PLAN.md (si están disponibles). No sustituyas decisiones aprobadas por propuestas. Solo entorno PoC aislado, datos sintéticos y recursos autorizados. No usar credenciales ni sistemas reales; no enviar información institucional a terceros. Registra bloqueos y no inventes evidencia. Respeta cambios ajenos. No desactives seguridad para conseguir pruebas verdes. No ejecutes acciones destructivas ni instalaciones externas sin autorización. Consulta las fuentes oficiales antes de afirmar versiones o requisitos normativos exactos.

## Procedimiento
1. Usa mecanismos estándar de Spring Security y Angular compatibles con versiones verificadas. Prefiere same-origin TLS, sesiones opacas en servidor y cookies HttpOnly, Secure y SameSite.
2. Garantiza renovación de identificador al autenticar, expiración absoluta/inactiva, invalidación de logout y revocación. Resuelve roles actuales en servidor; no confíes en campos de identidad del cliente.
3. Aplica CSRF en mutaciones, CSP restrictiva, Trusted Types donde corresponda, CORS restrictivo, no-store para contenido protegido y errores mínimos. Guards son solo UX; evita almacenamiento de credenciales en navegador.
4. Define DTOs explícitos, límites, validación e inventario de endpoints. Aplica deny default y protección de endpoints administrativos y operacionales.
5. Establece rate limiting justificado en login y contenido. Para acciones sensibles evalúa prueba de posesión estándar (p. ej. WebAuthn) con desafío acotado a sesión/acción y vigencia; documenta límites y brechas. IP y User-Agent no prueban equipo físico.
6. Verifica sesiones, cookies, CSRF, expiración, encabezados, validación y permisos mediante pruebas locales controladas y componentes reales; evidencia 401/403 cuando corresponda.

## Salida
Configuración, inventario API/OpenAPI, pruebas y matriz actualizada. Ninguna ruta alternativa omite autenticación/autorización.
