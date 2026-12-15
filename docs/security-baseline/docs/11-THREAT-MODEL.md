# Modelo de amenazas — alcance de laboratorio

D188. Activos: antecedentes judiciales e identidad civil, documentos/versions, políticas, roles, claves y shares, índices ciegos, auditoría, respaldos, credenciales técnicas, artefactos y código. Actores: usuario autorizado, usuario sin permisos, administrador TI/seguridad/tribunal, auditor, operador/custodio criptográfico, cuenta técnica comprometida, atacante externo. Datos sintéticos; evaluar accesos legítimos e intentos de elusión solo sobre laboratorio autorizado. Fronteras en doc 02.

| Amenaza | Controles | Pruebas / límite |
|---|---|---|
| Acceso indebido por ID directo o manipulación de contexto | PEP backend, ámbito confiable, reserva total, proyección | MOT-06/12, E2E-03/05 |
| Escalada por rol, grupo, delegación, aprobación propia | Maker-Checker, control de impacto, revalidación | ADM-02–09, E2E-08 |
| Inferencia por búsqueda, filtros, conteos, tiempos | Índices ciegos, evaluación de criterios, paginación autorizada, rate limits | BUS-02/03/09, E2E-22; no eliminar todos los canales laterales |
| Lectura DB/backups | Cifrado aplicación, ACL Oracle, backup protegido | CRI-01, BD-15; metadatos siguen visibles a privilegiados |
| Alteración/sustitución ciphertext y documentos | AEAD, AAD, integridad por segmentos y completitud | CRI-05/06/15 |
| Información histórica modificada/relación no autorizada | Versiones, FK compuestas, permisos de historial | PER-01–08, E2E-12/13 |
| Permiso revocado durante sesión/stream | Revisión, revalidación temporal y concurrencia | MOT-08/09, E2E-11/24; bytes previos no recuperables |
| Caída Oracle, OpenBao, PDP, auditoría | Fail Closed, aislamiento y recuperación | E2E-15/16/23, DR |
| Compromiso de clave o pérdida de infraestructura | Claves separadas, no borrado, DR, custodia | CRI-07–13, DR-01–09 |
| Restaurar políticas revocadas | Reconciliación, invalidar sesiones, nuevo epoch | DR-07, E2E-19 |
| Manipular auditoría | append-only, hashes, firma y custodia independiente | G07; intervalo no anclado y privilegio total son residuales |
| Exportación indebida | permiso y ALLOW por campo, control masivo, revalidación | ADM-12, E2E-06/21 |
| Exposición de secretos y cadena de suministro | TLS, TTL, SAST/SCA/SBOM, secretos fuera repo | CRI-12/14, G05/G06 |
| Backend completamente comprometido | Separación cuentas, mínimo privilegio, aislamiento, monitoreo | riesgo residual de credenciales decrypt; no prometer seguridad absoluta |
| Cliente autorizado copia contenido | minimización, auditoría y autorización de exportar/descargar | no se puede impedir toda copia de información ya mostrada |

Revisar autenticación/sesiones, validación de entradas, protección CSRF/CORS según arquitectura, inyección SQL, dependencias y configuración según ASVS aplicable. No ejecutar pruebas contra servicios externos/producción. Registrar amenazas nuevas, probabilidad/impacto según evidencia y propietario; no inventar evaluación de exposición efectiva.
