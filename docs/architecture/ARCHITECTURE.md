# Arquitectura de la PoC

La línea base es un monolito modular. Angular y clases de Spring se empaquetan en un solo JAR y se sirven desde el mismo origen de loopback. Spring Security actúa como PEP HTTP. El catálogo se consulta por JDBC contra Oracle 19c aislado, en Compose y en el JAR local. [ADR-009](ADR-009-oracle-runtime.md). Los límites de dependencia están en [ADR-011](ADR-011-limites-de-modulos.md) y los comprueba `ModuleBoundariesTest`. Los [flujos](DATA-FLOW.md) y las [amenazas](THREAT-MODEL.md) identifican el alcance. El [ADR de arranque](ADR-001-arranque-local.md) conserva el origen local.

| Módulo | Invariante |
| --- | --- |
| `shareds.security` | Valida la sesión antes del dominio y no llama al PDP ni al sobre. El cliente usa el estado de sesión solo para la UX. |
| `features` | Adapta HTTP por corte. No abre el sobre ni escribe `AuditStorage`. Un corte no depende de otro. |
| `shareds.authorization` | Decide por solicitud con sujeto, acción, recurso, motivo, versión y referencia. No descifra. La autoridad de un grant está separada de la lectura reservada. |
| `shareds.cryptography` | El sobre no autoriza ni audita. Solo `ReservedDocumentVerification` entrega texto claro, y solo con decisión vigente e integridad del ciphertext. La confirmación durable de auditoría ocurre antes de conservar ese texto para la respuesta. |
| `shareds.audit` | No autoriza ni descifra. La pesquisa comprueba el perfil auditor. La referencia de sesión no se reutiliza. El evento crítico se confirma antes de entregar contenido. |
| `shareds.support` | Distingue el motor JDBC y no depende de los otros módulos. |
| `shareds.causa` | Normaliza el RIT que comparten causas, documentos y delegaciones. No autoriza ni descifra. |

## Registro de decisiones

| ID | Estado | Alternativas y criterio de decisión |
| --- | --- | --- |
| ADR-001 | **IMPLEMENTADO**, pendiente de validación del equipo | Arranque del JAR en Windows contra el Oracle aislado. El primer corte usó otro motor; el arranque vigente no. |
| ADR-011 | **IMPLEMENTADO** en la PoC | Límites de los seis módulos y pruebas de dependencia. La aprobación formal del equipo sigue abierta. [ADR-011](ADR-011-limites-de-modulos.md) |
| DA-02 | **DECIDIDO** | Solo Oracle 19c aislado en Compose y en el JAR. La suite Maven aún no corre contra esa base. [ADR-009](ADR-009-oracle-runtime.md) |
| DA-03 | **CERRADA PARA LA POC** | Java 25 y cortes `features`/`shareds` dentro del monolito. El arquetipo es referencia de carpetas. Sin librería institucional ni microfrontend. [ADR-015](ADR-015-cortes-verticales.md) |
| DA-04 | **EN PROGRESO** | UC-02 usa rol de lector del mismo tribunal, `403` vacío y `200` con confirmación. Falta acordar el catálogo definitivo y validar el identificador al integrar datos. [ADR-003](ADR-003-autorizacion-causa-reservada.md) |
| DA-05 | **IMPLEMENTADO** en la PoC | Vigencia de hasta 30 minutos, revocación al confirmar, autoridad base vigente del otorgante y punto de decisión por solicitud. [ADR-006](ADR-006-delegaciones-temporales.md) |
| DA-06 | **RESUELTA PARA LA POC** | Ed25519 para ambas descargas, con aprovisionamiento local de claves públicas. En el entorno compartido quedan por definir alta, recuperación, atestación y refuerzo de identidad en mutaciones administrativas. [ADR-008](ADR-008-posesion-local.md) |
| DA-07 | **EN PROGRESO** | Proveedor externo local, formato, AAD y reenvoltura verificados para la PoC. Quedan por acordar la custodia operativa, la persistencia y el proveedor KMS. [ADR-004](ADR-004-cifrado-envelope.md) |
| DA-08 | **EN PROGRESO** | Bitácora separada con cuenta escritora y lectora: archivo H2 en local y `AUDIT_OWNER` en Compose. Filtros de UC-07 y referencia sintética de dispositivo. Quedan por aprobar custodia, retención y asociación de dispositivo del entorno compartido. [ADR-005](ADR-005-bitacora-durable.md) |
| DA-09 | **EN PROGRESO** | Sesión local sintética y TOTP en el login. [ADR-002](ADR-002-sesion-local.md) y [ADR-010](ADR-010-mfa-totp.md). El IdP institucional sigue pendiente. |

No consta aprobación formal del equipo para estas decisiones. Las propuestas posteriores al corte usan los skills especializados según las [fases del plan](../IMPLEMENTATION-PLAN.md).
