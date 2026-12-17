# ADR-013 · Cifrado selectivo con OpenBao Transit y Oracle

**Estado:** Aprobado · 16 de diciembre de 2026.

Decisión de diseño para el laboratorio del 13 de diciembre de 2026. La activación de claves sigue sujeta a evidencia de custodia y restauración.

## Inventario y alcance

El módulo `cryptography` ya implementa AES-GCM, acceso JDBC y verificación del tag antes de entregar contenido. El sobre anterior usa AES-KW y limita el documento a 1 MiB. La API judicial exige sesión, permiso por causa y prueba de posesión para la entrega, y utiliza una bitácora separada. El corte Oracle emplea Spring Boot 4, Java 21 y Oracle 19c. Las credenciales de despliegue se entregan fuera de Git. [Diseño de origen](ADR-004-cifrado-envelope.md) · [Perfil Oracle](ADR-009-oracle-runtime.md)

Se incorpora el contrato Transit en el mismo backend, con una tabla aditiva y activación explícita. Los sobres Transit incluyen un identificador de documento, versión inmutable, formato, alias y versión de KEK, DEK envuelta, nonce y ciphertext autenticado. La AAD vincula formato, dominio, documento y versión. La tabla y el formato independientes evitan interpretar sobres AES-KW históricos como tokens de Transit. La política de acceso y la prueba de posesión se aplican en el servidor. Angular recibe únicamente el resultado de una operación de negocio autorizada.

## Fronteras y fallos

| Actor o fallo | Control que se debe comprobar | Riesgo residual |
|---|---|---|
| Lector con copia de Oracle | DEK envuelta y KEK no exportable en Transit | Metadatos, tamaños y versiones continúan visibles |
| Cambio de contexto, nonce o contenido | AAD canónica, validación de formato y tag antes de liberar bytes | Un rollback a un conjunto histórico coherente requiere detección externa |
| Cuenta de aplicación comprometida | Identidad Transit por alias, sin facultades de administración | Un proceso autorizado puede observar el contenido en memoria |
| DBA privilegiado | Roles, identidad de servicio y auditoría separadas | La confianza en la autorización requiere controlar también quién puede modificar sus tablas |
| KEK recién rotada, respaldo incompleto o firma inválida | Registro firmado por una autoridad independiente, versión explícita y comprobación previa al commit | La firma depende de la corrección, vigencia y custodia del proceso de aprobación |
| KMS sellado o indisponible | Error de acceso al contenido y bloqueo de escritura, sin persistencia en claro | Indisponibilidad temporal y necesidad de recuperación conjunta |
| Interrupción de rewrap | Actualización condicional por revisión, conservación del ciphertext e históricos | La revocación de credenciales antiguas debe verificarse tras restaurar |

## Condición de activación

El responsable del laboratorio confirmó el 13 de diciembre que aún faltan custodios y destinos de respaldo independientes. La ceremonia, la aprobación de KEK y el tráfico protegido del nuevo vertical quedan bloqueados. La evidencia existente de UC-03 corresponde al proveedor anterior. Los gates CRYPTO-G1 a CRYPTO-G5 tienen su propia matriz de evidencia y decisión. [Plan de ejecución](../crypto/PLAN-EJECUCION.md) · [Estado de ejecución](../crypto/execution-status.md)
