# Política de seguridad — UNIJUD PoC

## Alcance
Solo entorno de pruebas aislado y datos sintéticos. No enviar código, datos o secretos institucionales a terceros no autorizados. Verificaciones de seguridad limitadas a la propia PoC y pruebas reproducibles autorizadas.

## Principios
Security by Design, Secure by Default, Zero Trust, mínimo privilegio, defensa en profundidad, deny by default, fail closed, separación de responsabilidades, privacidad y evidencia por diseño.

## Controles obligatorios
- TLS; sesiones opacas de servidor; cookies HttpOnly, Secure y SameSite; protección de fijación, expiración y revocación; CSRF en mutaciones; no credenciales en almacenamiento del navegador.
- Autorización en servidor por identidad, acción, recurso y contexto en cada solicitud. Roles y atributos vigentes. El cliente no proporciona autoridad. Denegaciones y restricciones obligatorias prevalecen. Guards solo UX.
- Grants acotados, vigentes, revocables, justificados y sin auto-otorgamiento; no subdelegación inicialmente. Verificar autoridad del otorgante; documentar pérdida de autoridad y concurrencia. No cachear decisiones inicialmente.
- Administrar permisos no implica poder leer contenido judicial. Simulación usa fixtures sintéticos y el modo excepcional representa datos protegidos mediante fixtures, nunca datos reales.
- AES-256-GCM mediante bibliotecas estándar; DEK por objeto/versión de cifrado, nonce único bajo cada clave, AAD estable, KEK externa, wrapping estándar, versionado, rotación y validación de integridad. Descifrado tras autorización. Nunca persistir texto plano reservado, incluso temporalmente. No liberar contenido no autenticado. Secretos fuera de Git y logs.
- Auditoría crítica durable antes de entregar contenido reservado; registro atómico para cambios de grants. Separar logs técnicos de evidencia forense. Append-only mediante privilegios de aplicación; documentar límites frente a DBA. Registrar referencia de sesión no reutilizable, request ID, UTC, usuario, acción, recurso, resultado, política, IP y User-Agent. No confiar en cabeceras de proxy no verificadas. IP/UA no prueban identidad del equipo.
- Firma/nonce de dispositivo: evaluar mecanismo estándar de prueba de posesión (p. ej. WebAuthn); vincular desafío a sesión y acción; documentar brecha si no se implementa, sin afirmar identificación física del equipo.
- DTOs mínimos, validación, límites, CSP, Trusted Types cuando sea compatible, CORS restrictivo, no-store para contenido reservado, errores sin datos internos, inventario de APIs y deny default. No desactivar controles Angular/Spring para resolver problemas.
- Rate limiting de login y contenido; parámetros justificados; evitar filtraciones de identidad. Endpoints operacionales protegidos.
- Fallos de identidad, autorización, claves o auditoría obligatoria: no entregar contenido reservado. No degradar seguridad para mejorar rendimiento.

## Verificación normativa
OWASP ASVS 5.0 como referencia principal: evaluar requisitos aplicables L2 y adoptar controles L3 relevantes como objetivo de alta exigencia. Verificar versión y referencias exactas en fuente oficial. No declarar certificación o cumplimiento de un nivel sin alcance y verificación completa. Complementar con OWASP API Security Top 10, Cheat Sheet Series, NIST SP 800-207, SP 800-218 SSDF, SP 800-57, SP 800-38D, STRIDE, CWE, CycloneDX y SLSA cuando aplique.

## Gestión de hallazgos
No aceptar vulnerabilidades altas/críticas abiertas que afecten el alcance. Clasificar y justificar falsos positivos con evidencia. Registrar limitaciones y riesgos residuales, sin ocultar fallos. Revisar cambios de seguridad con un revisor independiente cuando sea posible. No incluir secretos, sesiones utilizables ni contenido reservado en reportes.
