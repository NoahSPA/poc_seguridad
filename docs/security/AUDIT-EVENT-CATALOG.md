# Catálogo de eventos de auditoría

La bitácora de B05 se guarda en `UNIJUD_APP.auditoria_seguridad` dentro del Oracle aislado. El escritor y el lector usan el mismo modelo centralizado de la PoC; no se utiliza H2. Los logs operacionales conservan el identificador de solicitud y mensajes de disponibilidad. Los datos forenses se escriben en el almacén de auditoría. [OWASP ASVS 5.0.0, V16](https://github.com/OWASP/ASVS/blob/v5.0.0/5.0/en/0x25-V16-Security-Logging-and-Error-Handling.md)

| Acción | Resultado | Generación y garantía |
| --- | --- | --- |
| `RESERVED_CONTENT_ACCESS` | `RELEASE_AUTHORIZED` | La política autorizó y GCM autenticó los bytes. La fila se confirma antes de entregarlos al controlador HTTP. El evento expresa que se autorizó el envío. La recepción por el navegador no forma parte de este contrato. |
| `RESERVED_CONTENT_ACCESS` | `DENIED`, `UNAVAILABLE` | La política denegó la solicitud o el documento, las claves o su integridad impidieron preparar la respuesta. El registro se intenta con una sesión válida. La denegación o el fallo siguen bloqueando el contenido si la bitácora está indisponible. |
| `AUDIT_QUERY_EXECUTED` | `COMPLETED` | La base judicial confirmó al auditor y se consultó la página acotada. La fila de pesquisa se confirma antes de liberar resultados. |
| `AUDIT_QUERY_EXECUTED` | `DENIED`, `UNAVAILABLE` | La sesión carece del perfil auditor vigente o falló la lectura de la bitácora. La denegación devuelve `403` y el fallo de lectura devuelve `503`. La escritura se intenta si la cuenta escritora permanece disponible. |
| `SESSION_LOGIN_SUCCEEDED` | `COMPLETED` | El autenticador confirmó credencial y TOTP; se registra antes de devolver `204` y después de inicializar la sesión de auditoría. |
| `SESSION_LOGIN_FAILED` | `DENIED` | Credencial o TOTP inválidos; se registra sin actor autenticado y no expone el motivo detallado. |
| `SESSION_LOGOUT` | `COMPLETED` | La sesión autenticada fue invalidada; se registra antes de devolver `204`. |

## Campos y confianza

`GRANT_CREATED` y `GRANT_REVOKED` registran `COMPLETED` con el RIT y `delegacionId`. Cada evento comparte la transacción de la fila que crea o revoca el grant. El vencimiento se deriva de la ventana temporal en cada solicitud.

`PUBLIC_CASE_CREATED` y `RESERVED_CASE_CREATED` registran `COMPLETED` con el RIT. La fila judicial se revierte si la bitácora no confirma el evento. El almacén judicial y la bitácora no comparten una transacción: si el proceso cae después de confirmar el evento y antes del commit judicial, puede quedar un evento sin fila. El alta reservada no escribe documento.

`EXCEPTIONAL_ACCESS_GRANTED` identifica el alta administrativa y comparte la transacción del grant. La revocación usa `GRANT_REVOKED` con el mismo identificador. `SIMULATION_ACCESS` registra autorización de envío, denegación o indisponibilidad del modo excepcional. Motivo y ticket quedan en el grant, fuera del evento pesquisable.

Cada fila tiene ID y UTC de servidor, identificador de solicitud generado por el servidor, usuario, referencia aleatoria de sesión exclusiva de auditoría, acción, recurso cuando aplica, resultado, decisión de política y versión cuando corresponde, IP de la conexión y referencia de dispositivo si existe. La referencia de auditoría se genera al autenticar y nunca actúa como credencial. La IP proviene de la conexión de Tomcat. `X-Forwarded-For` y otras cabeceras de proxy carecen de autoridad en la PoC.

El modelo Oracle vigente persiste además `IP_ORIGEN`, `AGENTE` y `DISPOSITIVO_REF`. Estos campos se normalizan y recortan; no contienen credenciales, cookies ni contenido reservado. Las denegaciones anónimas solo conservan el request ID, acción, resultado y contexto de red disponible.

El agente se reduce a un token de familia y versión reconocidas o a `otro`. La referencia de dispositivo se obtiene de un fixture de servidor asociado a la identidad sintética. Permite demostrar el filtro, pero necesita una asociación verificada con el dispositivo antes de usarse como señal. La bitácora excluye credenciales, cookies, claves, contenido reservado y valores de filtros de pesquisa. Los IDs de decisión y solicitud permiten correlacionar un caso sin exponer los bytes del documento.

## Retención propuesta y alcance pendiente

Propuesta para la PoC: custodiar la bitácora sintética durante 30 días o hasta el cierre del ejercicio, según aprobación del equipo. Usar una copia aislada para preservación y restauración y retirar archivos únicamente desde la operación autorizada. El escritor y el lector carecen de permisos de borrado y modificación. El propietario de la BD o un operador con privilegios sobre archivos sigue formando parte de la frontera de confianza. Este corte no declara inmutabilidad frente a ellos.

La integración futura debe cubrir eventos de credenciales, revocación, grants, simulación y rotación y distinguir resultados específicos de integridad o claves cuando el contrato lo requiera. El cambio de grants y su evento requieren atomicidad en B03/B05. Las comprobaciones SEC-022 a SEC-024 corresponden a los eventos anteriores y a la entrega de contenido.
