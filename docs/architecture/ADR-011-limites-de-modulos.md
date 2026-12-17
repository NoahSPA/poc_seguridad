# ADR-011 · Límites de módulos de la PoC

**Estado:** Aprobado · 16 de diciembre de 2026.

11 de diciembre de 2026. Decisión de la PoC sobre el monolito que ya está en el código. No cierra IdP, KMS ni la verificación E2E con Oracle.

## Decisión

Un solo proceso Spring Boot. Seis módulos con dependencias en un solo sentido:

Los nombres de paquete vigentes están en [ADR-015](ADR-015-cortes-verticales.md). Las prohibiciones de esta tabla no cambian.

| Módulo | Puede depender de | No depende de |
| --- | --- | --- |
| `shareds.support` | Bibliotecas de plataforma | Identidad, causas, autorización, cifrado y auditoría |
| `shareds.audit` | `shareds.support` | Identidad, causas, autorización y cifrado |
| `shareds.authorization` | `shareds.audit`, para el evento atómico del grant | Cifrado, adaptadores HTTP e identidad |
| `shareds.cryptography` | `shareds.support` en el mantenimiento. Solo `ReservedDocumentVerification` llama a autorización y auditoría | Adaptadores HTTP e identidad |
| `shareds.security` | `shareds.audit`, para la referencia de sesión | Autorización, cifrado y adaptadores de causas |
| `features` | Autorización, la verificación del documento y la prueba de posesión | El sobre, la KEK y `AuditStorage`. Un corte no depende de otro |
| `shareds.causa` | Bibliotecas de plataforma | Autorización, cifrado, auditoría y adaptadores HTTP |

El arranque solo prepara la bitácora. `Cipher` y `KeyGenerator` permanecen en `cryptography`. El sobre, `KeyProvider` y el almacén de ciphertext son de paquete. Los controladores no los nombran. La tabla `documento_reservado` solo aparece en el código de producción de `cryptography` y en las migraciones.

## Alternativa

Extraer servicios remotos para PDP, KMS y bitácora. Queda fuera: el plan no justifica esa infraestructura para la PoC y añadiría puntos de fallo sin una necesidad demostrada.

## Consecuencias

Las reglas viven en `ModuleBoundariesTest` y fallan si un cambio cruza estos límites. Tres lecturas JDBC quedan dentro del módulo que las posee y no crean dependencia de paquete: el catálogo público, el perfil que habilita la revocación de sesiones y la referencia sintética de dispositivo que la bitácora copia al evento. Esas lecturas no abren el sobre.

El comportamiento de cada flujo —denegar, fallar cerrado y confirmar el evento antes de entregar— sigue en las pruebas SEC. Esta decisión no las reemplaza. La aprobación formal del equipo continúa abierta.
