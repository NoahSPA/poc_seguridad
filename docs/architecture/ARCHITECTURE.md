# Arquitectura y decisiones pendientes

La línea base es un monolito modular. Angular y clases de Spring se empaquetan en un solo JAR y se sirven desde el mismo origen de loopback. Spring Security actúa como PEP HTTP. La proyección pública consulta H2 mediante JDBC. El [ADR de arranque](ADR-001-arranque-local.md), los [flujos](DATA-FLOW.md) y las [amenazas](THREAT-MODEL.md) identifican el alcance real y el diseño propuesto.

| Módulo propuesto | Responsabilidad e invariante |
| --- | --- |
| Identidad/API | El servidor valida sesión y protege rutas antes de invocar el dominio. El cliente usa el estado de sesión solo para la UX. |
| Judicial y autorización | Resolver recurso y clasificación en servidor. Una decisión expresa sujeto, acción, recurso, motivo, versión y referencia. Restricciones obligatorias prevalecen y la política se evalúa por solicitud. |
| Grants y simulación | Concurrencia y auditoría de cambios transaccionales. La autoridad de otorgamiento está separada de la lectura reservada. |
| Cifrado | Entregar contenido solo con autorización vigente, autenticidad del ciphertext y auditoría durable. Interfaz del proveedor de claves adaptable a KMS. |
| Auditoría y operación | Únicamente el auditor pesquisa. Referencia de sesión no reutilizable. Separar eventos forenses de logs técnicos. Eventos críticos durables antes de entregar contenido. |

## Registro de decisiones

| ID | Estado | Alternativas y criterio de decisión |
| --- | --- | --- |
| ADR-001 | **IMPLEMENTADO**, pendiente de validación del equipo | Arranque nativo en Windows y H2 en memoria para fixtures públicos. Validar infraestructura de demo antes de adoptar Compose. |
| DA-02 | **PENDIENTE** | H2 persistente con cuentas separadas u Oracle aislado. Exigir respaldo, reinicio verificable, transacciones y separación de privilegios para auditoría y claves. |
| DA-03 | **PENDIENTE** | Arquetipo institucional frente a módulo actual. Elegir por capacidad de operar, build reproducible e integración autorizada. |
| DA-04 | **EN PROGRESO** | UC-02 usa rol de lector del mismo tribunal, `403` vacío y `200` con confirmación. Falta acordar el catálogo definitivo y validar el identificador al integrar datos. [ADR-003](ADR-003-autorizacion-causa-reservada.md) |
| DA-05 | **IMPLEMENTADO** en la PoC | Vigencia de hasta 30 minutos, revocación al confirmar, autoridad base vigente del otorgante y punto de decisión por solicitud. [ADR-006](ADR-006-delegaciones-temporales.md) |
| DA-06 | **RESUELTA PARA LA POC** | Ed25519 para ambas descargas, con aprovisionamiento local de claves públicas. En el entorno compartido quedan por definir alta, recuperación, atestación y refuerzo de identidad en mutaciones administrativas. [ADR-008](ADR-008-posesion-local.md) |
| DA-07 | **EN PROGRESO** | Proveedor externo local, formato, AAD y reenvoltura verificados para la PoC. Quedan por acordar la custodia operativa, la persistencia y el proveedor KMS. [ADR-004](ADR-004-cifrado-envelope.md) |
| DA-08 | **EN PROGRESO** | Bitácora H2 separada con cuenta escritora y lectora, filtros de UC-07 y referencia sintética de dispositivo. Quedan por aprobar custodia, retención y asociación de dispositivo del entorno compartido. [ADR-005](ADR-005-bitacora-durable.md) |
| DA-09 | **EN PROGRESO** | Sesión local sintética para SEC-002 implementada. [ADR-002](ADR-002-sesion-local.md) documenta duración y límite local. Validar IdP/MFA, revocación por cuenta y sesiones concurrentes antes de ampliar alcance. |

No consta aprobación formal del equipo para estas decisiones. Las propuestas posteriores al corte usan los skills especializados según las [fases del plan](../IMPLEMENTATION-PLAN.md).
