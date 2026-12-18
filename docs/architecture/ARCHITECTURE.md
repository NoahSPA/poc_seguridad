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
| ADR-001 | **APROBADO** · 16 de diciembre de 2026 | Arranque del JAR en Windows contra el Oracle aislado. El primer corte usó otro motor; el arranque vigente no. |
| ADR-002 | **APROBADO** · 16 de diciembre de 2026 | Sesión opaca local y cookie `__Host-UNIJUD`. [ADR-002](ADR-002-sesion-local.md) |
| ADR-003 | **APROBADO** · 16 de diciembre de 2026 | UC-02 usa rol de lector del mismo tribunal, `403` vacío y `200` con confirmación. [ADR-003](ADR-003-autorizacion-causa-reservada.md) |
| ADR-004 | **APROBADO** · 16 de diciembre de 2026 | Sobre AES-GCM con DEK envuelta. La custodia operativa del KMS sigue en su runbook. [ADR-004](ADR-004-cifrado-envelope.md) |
| ADR-005 | **APROBADO** · 16 de diciembre de 2026 | Bitácora separada con cuenta escritora y lectora. [ADR-005](ADR-005-bitacora-durable.md) |
| ADR-006 | **APROBADO** · 16 de diciembre de 2026 | Vigencia de hasta 30 minutos, revocación al confirmar, autoridad base vigente del otorgante y punto de decisión por solicitud. [ADR-006](ADR-006-delegaciones-temporales.md) |
| ADR-007 | **APROBADO** · 16 de diciembre de 2026 | Simulación excepcional con grant de 1 a 30 minutos. [ADR-007](ADR-007-simulacion-excepcional.md) |
| ADR-008 | **APROBADO** · 16 de diciembre de 2026 | Ed25519 para ambas descargas, con aprovisionamiento local de claves públicas. [ADR-008](ADR-008-posesion-local.md) |
| ADR-009 | **APROBADO** · 16 de diciembre de 2026 | Solo Oracle 19c aislado en Compose y en el JAR. La suite Maven aún no corre contra esa base. [ADR-009](ADR-009-oracle-runtime.md) |
| ADR-010 | **APROBADO** · 16 de diciembre de 2026 | TOTP en el login local. El IdP institucional sigue fuera de este corte. [ADR-010](ADR-010-mfa-totp.md) |
| ADR-011 | **APROBADO** · 16 de diciembre de 2026 | Límites de los módulos y pruebas de dependencia. [ADR-011](ADR-011-limites-de-modulos.md) |
| ADR-012 | **APROBADO** · 16 de diciembre de 2026 | Alcance de la evaluación de seguridad y de G5. [ADR-012](ADR-012-alcance-g5.md) |
| ADR-013 | **APROBADO** · 16 de diciembre de 2026 | Cifrado selectivo con OpenBao Transit y Oracle. [ADR-013](ADR-013-transit-oracle.md) |
| ADR-014 | **APROBADO** · 16 de diciembre de 2026 | Alta de causa pública y reservada en el catálogo sintético. [ADR-014](ADR-014-alta-causas.md) |
| ADR-015 | **APROBADO** · 16 de diciembre de 2026 | Java 25 y cortes `features`/`shareds` dentro del monolito. El arquetipo es referencia de carpetas. [ADR-015](ADR-015-cortes-verticales.md) |
| ADR-016 | **APROBADO** · 16 de diciembre de 2026 | Activación de escrituras coordinada en Oracle. [ADR-016](ADR-016-activacion-oracle.md) |
| ADR-017 | **APROBADO PARA LA PoC** · 17 de diciembre de 2026 | Cadena de suministro técnica dentro del laboratorio; aceptación institucional fuera de alcance. [ADR-017](ADR-017-alcance-cadena-suministro-poc.md) |

Las decisiones de este registro quedan aprobadas para la PoC. Las propuestas posteriores al corte usan los skills especializados según las [fases del plan](../IMPLEMENTATION-PLAN.md).
