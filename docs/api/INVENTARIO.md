# Inventario HTTP de la PoC

La narración de este archivo se mantiene. La fuente normativa del contraste automático es [`endpoints.approved.json`](endpoints.approved.json). El comando `scripts/verify-api-contract.ps1` compara ese JSON con el registro real de `RequestMappingHandlerMapping` y con el OpenAPI 3.0.3 generado en `evidence/api-security/openapi.json`. Una ruta vigente que no esté en el JSON es bloqueante. `HISTORICO` y `CONDICIONAL` explican una ausencia. El estado de la última corrida no equivale a verificación de autorización.

Todas las rutas se sirven únicamente en HTTPS de loopback con el arranque documentado. La política de Spring Security deniega por defecto. La pantalla usa `/api/v1/modelo`. El permiso judicial se lee de `USUARIO_ROL` y `ROL_PERMISO`.

| Método y ruta | Permiso | Resultado |
| --- | --- | --- |
| `GET /api/v1/modelo/permisos` | Cuenta en `USUARIO` | `200` con `usuario` y códigos. `403` si la cuenta no está en el modelo. |
| `GET /api/v1/modelo/causas` | `CAUSA_LISTAR`, `CAUSA_BUSCAR` o `CAUSA_VISUALIZAR` | Lista o consulta. No devuelve carátula. `400` RIT inválido, `404` inexistente, `403` sin permiso. |
| `POST /api/v1/modelo/causas` | `CAUSA_CREAR` | `201`. Cuerpo `rit`, `caratula` y `clasificacion` (`PUBLICA` o `RESERVADO`). El tribunal lo fija el servidor; la respuesta devuelve la clasificación efectiva sin carátula. `400` para clasificación inválida. |
| `POST /api/v1/modelo/causas/modificacion` | `CAUSA_MODIFICAR` | Cambia el estado. No escribe carátula. |
| `GET /api/v1/modelo/documentos` | `DOCUMENTO_LISTAR` | Lista sin contenido. |
| `GET /api/v1/modelo/documentos/{id}/contenido` | `DOCUMENTO_DESCARGAR` | Entrega el contenido autorizado. |
| `GET /api/v1/modelo/documentos/{id}/visualizacion` | `DOCUMENTO_VISUALIZAR` | Entrega una representación Base64 para el visor PDF local; no sustituye ni habilita la descarga. |
| `POST /api/v1/modelo/documentos/archivo` | `DOCUMENTO_CREAR` | Recibe un PDF `multipart/form-data`, valida firma `%PDF-` y tamaño máximo de 10 MiB; persiste solo cifrado. |
| `POST /api/v1/modelo/reservas` | `CAUSA_RESERVAR` | Pasa la causa a `RESERVADO`. |
| `POST /api/v1/modelo/reservas/levantamiento` | `CAUSA_LEVANTAR_RESERVA` | Vuelve a `RESTRINGIDO`. `409` si no hay reserva. |
| `POST /api/v1/modelo/autorizaciones` | `CAUSA_AUTORIZAR_ACCESO` | `204`. El otorgante no se aprueba a sí mismo. |
| `POST /api/v1/modelo/autorizaciones/revocacion` | `CAUSA_REVOCAR_ACCESO` | `204`. |
| `GET /api/v1/modelo/simulacion` | `CAUSA_REGLAS_SIMULAR` | Efecto `ALLOW` o `DENY`. No inserta una regla. |
| `GET /api/v1/modelo/reglas` | `CAUSA_REGLAS_CONSULTAR` | Lista sin motivo. |
| `POST /api/v1/modelo/roles` | `ROL_ASIGNAR` | `204`. No hacia la propia cuenta. |
| `POST /api/v1/modelo/permisos` | `PERMISO_ASIGNAR` | `204`. `DOCUMENTO_EXPORTAR` responde `409`. |
| `POST /api/v1/modelo/politicas/borrador` | `POLITICA_MODIFICAR` | Solo un borrador. Una política publicada responde `409`. |

Las rutas históricas de causa pública, causa reservada, delegación y simulación fueron retiradas. La API vigente expone únicamente el modelo `/api/v1/modelo`, sesión, auditoría y carga/visualización/descarga de documentos.

Todas las rutas se sirven únicamente en HTTPS de loopback con el arranque documentado. La política de Spring Security deniega por defecto. La UI puede decidir qué mostrar y la API comprueba el permiso en el servidor.

| Método y ruta | Requisito | Resultado |
| --- | --- | --- |
| `GET /`, `/index.html`, `/main.js`, `/styles.css` | Acceso a pantalla de login | Archivo correspondiente. |
| `GET /api/v1/csrf` | Sesión anónima o autenticada del mismo origen | `200` con nombre del header y token CSRF enmascarado. `Cache-Control` impide almacenar la respuesta. |
| `POST /api/v1/sesion` | Formulario `username`, `password` y `otp` de 6 dígitos, token CSRF válido y presupuesto de login | `204` y renovación de identificador solo si la clave y el TOTP vigente son válidos. `401` si falta o falla cualquiera de los dos, `403` sin CSRF válido y `429` al superar el límite. |
| `GET /api/v1/sesion` | Sesión válida con `CONSULTA` | `204` con sesión válida, `401` sin sesión. |
| `GET /api/v1/perfil` | Sesión válida con `CONSULTA` | `200` con `usuario`, `rol`, `tribunal`, `proposito` y `permisos` (`nombre`, `alcance`, `estado`). El servidor resuelve la cuenta autenticada en los perfiles vigentes. `401` sin sesión y `503` con cuerpo vacío si el catálogo no responde. Las respuestas usan `no-store`. Un parámetro o encabezado de identidad no cambia la cuenta. |
| `POST /api/v1/sesion/logout` | Token CSRF válido | `204` e invalidación del estado de sesión. `403` cuando falta el token exigido. |
| `POST /api/v1/sesion/revocacion` | Sesión de `ADMIN_PERMISOS`, CSRF y JSON `{"usuario":"…"}` | `204` e invalidación de las sesiones de esa cuenta. `403` sin autoridad, `400` si el cuerpo trae otro campo y `401` en la cuenta revocada. |
| `GET /api/v1/causas/publicas?rit=…` | Sesión válida con `CONSULTA` | `200` con `rit`, `tipoProcedimiento`, `tribunal`, `estado`. `400` para entrada inválida y `404` cuando no hay fila pública. `401` sin sesión válida y `403` si la identidad carece del permiso. |
| `POST /api/v1/causas/publicas` | Sesión autenticada, CSRF y perfil judicial `CONSULTA` | JSON exacto `rit` y `estado` (`En tramitación` o `Terminada`). `201` con el mismo DTO público. El tribunal y el tipo salen del perfil, no del cliente. `400` si el cuerpo trae otro campo o un estado fuera de la lista, `403` sin sesión autenticada, sin CSRF o sin el rol, `409` si el RIT ya está ocupado y `503` si falla la bitácora. El alta se revierte si el evento no se confirma. |
| `GET /api/v1/causas/reservadas?rit=…` | Sesión válida, rol vigente `LECTOR_RESERVADO` y tribunal del sujeto igual al de la causa | `200` con `{"resultado":"AUTORIZADO"}`. `400` para formato inválido, `401` sin sesión válida, `403` ante denegación o RIT válido ajeno al catálogo restringido, `503` ante indisponibilidad de la política. Los errores tienen cuerpo vacío y las respuestas usan `no-store`. |
| `POST /api/v1/causas/reservadas` | Sesión autenticada, CSRF y perfil `LECTOR_RESERVADO` | JSON exacto `{"rit":"…"}`. `201` con `rit` y `clasificacion` `RESERVADA`. El tribunal sale del perfil. `400` si llega otro campo, `403` sin sesión autenticada, sin CSRF o sin el rol, `409` si el RIT ya está ocupado y `503` si falla la bitácora. No crea documento cifrado. |
| `GET /api/v1/causas/reservadas/contenido/verificacion?rit=…` | La misma autorización por causa, verificada antes de consultar el sobre | `204` si el servidor autentica el descifrado. `400` para formato inválido, `401` sin sesión válida, `403` si la política deniega, `404` si la causa autorizada carece de sobre, `503` si fallan integridad, KEK o persistencia. Todas las respuestas tienen cuerpo vacío y usan `no-store`. |
| `GET /api/v1/causas/reservadas/contenido?rit=…` | Sesión, autorización por causa, sobre autenticado y evento durable confirmado | `200` con adjunto sintético y `no-store`. `400` para formato inválido, `401` sin sesión, `403` por política, `404` si falta el sobre, `429` por límite y `503` si falla el almacenamiento, la criptografía o la auditoría. Los errores dejan el cuerpo vacío. |
| `GET /api/v1/auditoria/eventos` | Sesión y perfil `AUDITOR` vigente en el servidor | `200` con una página y `no-store`, tras confirmar el evento de pesquisa. `401` sin sesión, `403` sin perfil, `400` para filtros inválidos y `503` si falla la lectura o escritura de auditoría. |

El RIT de la PoC usa una letra, un correlativo positivo de hasta nueve dígitos y un año de cuatro dígitos, separados por guiones. Las consultas normalizan espacios exteriores y mayúsculas. La clasificación restringida prevalece sobre una proyección pública para el mismo RIT. La aprobación del catálogo de metadatos se sigue en DA-04. [Política de causas reservadas](../architecture/ADR-003-autorizacion-causa-reservada.md)

Pesquisa acepta `usuario`, `desde`, `hasta`, `ip`, `dispositivo`, `accion`, `resultado`, `offset` y `limite`. La referencia de dispositivo en esta PoC procede de un fixture de servidor. Los eventos usan `X-Request-ID` generado en servidor para correlación. [Catálogo de auditoría](../security/AUDIT-EVENT-CATALOG.md)

| Método y ruta | Contrato de delegación |
| --- | --- |
| `POST /api/v1/delegaciones` | Sesión y CSRF. JSON con `rit`, `beneficiario`, `duracionMinutos`, `motivo` y `ticket` opcional. `201` devuelve `id`, alcance y vigencia. `400` para datos inválidos, `403` si la política deniega y `503` si falla la transacción. |
| `POST /api/v1/delegaciones/{id}/revocacion` | Sesión del otorgante y CSRF. `204` tras confirmar la revocación o si el otorgante ya la confirmó. `403` para ID ajeno o inexistente y `503` si falla la transacción. |

Usa `lector-civil` como otorgante y `consulta-demo` como beneficiario de `C-310-2026` en el [arranque auditado](../operations/AUDITORIA-LOCAL.md). Obtén el header y token desde `GET /api/v1/csrf` y envíalo en ambas mutaciones dentro de la sesión del otorgante. Conserva el `id` del `201` para revocar. [Política de delegación](../architecture/ADR-006-delegaciones-temporales.md)

| Método y ruta | Contrato UC-04 |
| --- | --- |
| `GET /api/v1/simulacion` | Perfil de soporte. `200` con ejemplo sintético fijo. |
| `POST /api/v1/simulacion/grants` | Admin del tribunal con CSRF. Igual JSON que delegación, con motivo y ticket obligatorios. `201` al confirmar el grant y su evento. Se revoca por `POST /api/v1/delegaciones/{id}/revocacion`. |
| `GET /api/v1/simulacion/excepcional/contenido?rit=…` | Sesión de soporte con grant excepcional vigente para ese RIT. `200` con adjunto sintético después de confirmar su auditoría. `403` sin permiso y `503` ante fallos de dependencias críticas. |

Para probar UC-04, usa el [arranque auditado](../operations/AUDITORIA-LOCAL.md) con fixtures cifrados e inyecta dos claves sintéticas distintas de al menos 15 caracteres en `POC_ADMIN_PASSWORD` y `POC_SOPORTE_PASSWORD` antes de arrancar. Accede como `admin-demo` y concede a `soporte-demo` acceso a `C-310-2026` con duración, motivo y ticket. Usa la sesión de soporte para comprobar el adjunto. [ADR-007](../architecture/ADR-007-simulacion-excepcional.md)

La pantalla de `/` muestra, al iniciar sesión, la cuenta, su propósito y la tabla de permisos que el servidor resolvió. Después ejecuta los flujos con la sesión que corresponda: consulta pública, alta pública, acceso reservado, alta reservada, verificación del sobre, descarga con prueba de posesión, delegación, revocación, simulación, grant excepcional y pesquisa. `consulta-demo` usa Alta pública. `lector-civil` usa Alta reservada. El alta reservada no adjunta documento. El perfil es informativo: cada permiso lo sigue decidiendo la API en la operación. La clave privada Ed25519 queda solo en memoria del navegador y se descarta al cerrar sesión.

### Prueba de posesión en entregas

Con el perfil optativo `unijud.transit.enabled=true`, `/api/v1/causas/reservadas/version-documental` recibe `rit` y `version`. GET usa el desafío `LECTURA_TRANSIT`, las cabeceras de mismo origen y el permiso de lectura del objeto. POST usa `ESCRITURA_TRANSIT`, CSRF, cuerpo `application/octet-stream` de hasta 10 MiB y `Idempotency-Key` UUID. El tribunal y el escritor se resuelven en servidor. Un alta devuelve 201, una repetición idéntica 204 y una colisión 409. Las respuestas llevan `no-store`. La aceptación E2E depende del gestor y del manifiesto aprobados. [Operación Oracle](../crypto/oracle-transit.md)

Los `GET` de contenido reservado, contenido excepcional y pesquisa exigen `Sec-Fetch-Site: same-origin`, `Sec-Fetch-Mode` en `cors` o `same-origin`, y `Sec-Fetch-Dest: empty`. El navegador los añade en la llamada de Angular. Si faltan o indican otro sitio, la API responde `403` vacío con `no-store` y no consume la prueba de posesión. Las mutaciones siguen en `POST` con CSRF.

`POST /api/v1/posesion/desafio?operacion=RESERVADO&rit=…` requiere sesión, CSRF y clave pública provisionada. Para `/api/v1/simulacion/excepcional/contenido` usa `operacion=EXCEPCIONAL`. La respuesta `200` entrega `mensaje` y `expira`. En la misma sesión, firma los bytes UTF-8 exactos de `mensaje` con Ed25519 y envía la firma Base64URL sin relleno en `X-Device-Proof` al pedir el adjunto. Provisión de ejemplo: `POC_POSSESSION_LECTOR_CIVIL` y `POC_POSSESSION_SOPORTE_DEMO` contienen la clave pública DER SPKI codificada Base64. La firma faltante, inválida, vencida o reutilizada devuelve `403`. Los límites de entrega y emisión responden `429` con `Retry-After: 60`. Las pruebas con `start.ps1 -BuildOnly` generan y firman desafíos con claves sintéticas. [ADR-008](../architecture/ADR-008-posesion-local.md)
