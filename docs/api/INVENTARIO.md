# Inventario HTTP de la PoC

Todas las rutas se sirven únicamente en HTTPS de loopback con el arranque documentado. La política de Spring Security deniega por defecto. La UI puede decidir qué mostrar y la API comprueba el permiso en el servidor.

| Método y ruta | Requisito | Resultado |
| --- | --- | --- |
| `GET /`, `/index.html`, `/main.js`, `/styles.css` | Acceso a pantalla de login | Archivo correspondiente. |
| `GET /api/v1/csrf` | Sesión anónima o autenticada del mismo origen | `200` con nombre del header y token CSRF enmascarado. `Cache-Control` impide almacenar la respuesta. |
| `POST /api/v1/sesion` | Formulario `username` y `password`, token CSRF válido y presupuesto de login | `204` y renovación de identificador. `401` para fallo de credenciales, `403` sin CSRF válido y `429` al superar el límite. |
| `GET /api/v1/sesion` | Sesión válida con `CONSULTA` | `204` con sesión válida, `401` sin sesión. |
| `POST /api/v1/sesion/logout` | Token CSRF válido | `204` e invalidación del estado de sesión. `403` cuando falta el token exigido. |
| `POST /api/v1/sesion/revocacion` | Sesión de `ADMIN_PERMISOS`, CSRF y JSON `{"usuario":"…"}` | `204` e invalidación de las sesiones de esa cuenta. `403` sin autoridad, `400` si el cuerpo trae otro campo y `401` en la cuenta revocada. |
| `GET /api/v1/causas/publicas?rit=…` | Sesión válida con `CONSULTA` | `200` con `rit`, `tipoProcedimiento`, `tribunal`, `estado`. `400` para entrada inválida y `404` cuando no hay fila pública. `401` sin sesión válida y `403` si la identidad carece del permiso. |
| `GET /api/v1/causas/reservadas?rit=…` | Sesión válida, rol vigente `LECTOR_RESERVADO` y tribunal del sujeto igual al de la causa | `200` con `{"resultado":"AUTORIZADO"}`. `400` para formato inválido, `401` sin sesión válida, `403` ante denegación o RIT válido ajeno al catálogo restringido, `503` ante indisponibilidad de la política. Los errores tienen cuerpo vacío y las respuestas usan `no-store`. |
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

La pantalla de `/` ejecuta estos flujos con la sesión que corresponda: consulta pública, acceso reservado, verificación del sobre, descarga con prueba de posesión, delegación, revocación, simulación, grant excepcional y pesquisa. La clave privada Ed25519 queda solo en memoria del navegador y se descarta al cerrar sesión. Cada permiso lo decide la API.

### Prueba de posesión en entregas

`POST /api/v1/posesion/desafio?operacion=RESERVADO&rit=…` requiere sesión, CSRF y clave pública provisionada. Para `/api/v1/simulacion/excepcional/contenido` usa `operacion=EXCEPCIONAL`. La respuesta `200` entrega `mensaje` y `expira`. En la misma sesión, firma los bytes UTF-8 exactos de `mensaje` con Ed25519 y envía la firma Base64URL sin relleno en `X-Device-Proof` al pedir el adjunto. Provisión de ejemplo: `POC_POSSESSION_LECTOR_CIVIL` y `POC_POSSESSION_SOPORTE_DEMO` contienen la clave pública DER SPKI codificada Base64. La firma faltante, inválida, vencida o reutilizada devuelve `403`. Los límites de entrega y emisión responden `429` con `Retry-After: 60`. Las pruebas con `start.ps1 -BuildOnly` generan y firman desafíos con claves sintéticas. [ADR-008](../architecture/ADR-008-posesion-local.md)
