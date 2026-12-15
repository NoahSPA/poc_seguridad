# Arquitectura criptográfica

```mermaid
flowchart LR
  U[Usuario autenticado] --> P[Autorización por causa y posesión]
  P --> A[Auditoría durable]
  A --> J[Spring Boot · sobre AES-256-GCM]
  I[Agent de identidad] -->|archivo de token temporal| J
  J -->|TLS con CA| B[OpenBao Transit]
  J -->|sobre y decisión| O[Oracle · documentos y activación]
  S[Custodia y raíz Ed25519 externa] -->|aprobación firmada| J
  S -->|publicación coordinada| O
  R[Proceso rewrap] -->|identidad exclusiva| B
  R -->|vista de metadatos y CAS| O
```

Formato 1 conserva la AAD canónica con identificador de formato, dominio, UUID documental y versión de contenido. El vínculo causa–UUID está en Oracle bajo autoridad del dueño del esquema. El alias fijo se usa como dominio criptográfico y el documento puede cambiar de clasificación sin recifrar. Una futura reutilización de UUID entre entornos o dominios requiere un formato de AAD nuevo, un plan de migración y pruebas de lectura histórica.

AES-256-GCM usa nonce aleatorio de 96 bits, etiqueta de 128 bits y una DEK nueva por versión documental. Se persisten ciphertext con etiqueta, nonce, wrapper, alias, versión KEK y referencias de decisión e idempotencia. La reserva y sus permisos se evalúan antes de llamar a unwrap. El backend comprueba la autorización vigente y registra el evento durable antes de entregar bytes. Los buffers limpiados en Java reducen exposición durante su vida conocida. JCA, TLS y el recolector de la JVM pueden conservar copias fuera del control del código. Mantener los diagnósticos y volcados de heap restringidos al operador autorizado.

## Escritura y revocación

```mermaid
sequenceDiagram
  participant API as Backend autorizado
  participant Bao as OpenBao TLS
  participant DB as Oracle
  participant Op as Operador coordinador
  API->>DB: Leer pin y comparar aprobación firmada
  API->>Bao: Verificar clúster y KEK, generar DEK
  API->>API: Cifrar y comprobar vigencia
  API->>DB: INSERT · trigger bloquea fila de activación
  API->>API: Revalidar firma, digest y versión
  API->>DB: Releer pin bajo bloqueo
  API->>DB: Confirmar o revertir
  Op->>DB: Cerrar activación y confirmar
  Op->>Bao: Ejecutar cambio ya autorizado
```

El trigger de `06-activation-fence.sql` toma un lock de fila de Oracle para inserciones y rewrap. Cerrar o reemplazar la aprobación usa esa misma fila. Si el cierre confirma primero, la escritura falla. Si la escritura gana el bloqueo, el cierre espera a su confirmación o rollback. El proceso de rotación debe esperar el commit del cierre antes de tocar la KEK. El bloqueo es compartido por todas las instancias que usan la misma PDB y no incluye llamadas a OpenBao. El timeout de espera es cuatro segundos. La vigencia se comprueba en el trigger y antes de confirmar desde Java. Una transacción en curso puede cruzar la hora de expiración durante el procesamiento final del commit, por lo que los operadores programan el cierre con margen y observan su confirmación.

No hay transacción distribuida con Transit. Un operador privilegiado que cambie el estado del gestor fuera de este protocolo puede introducir una carrera entre la observación remota y el commit. Restringir la identidad de rotación al proceso coordinado y revisar su registro. Las claves históricas se conservan para lectura después de autorización. Un reintento de una escritura ya confirmada comprueba clave de idempotencia y contenido, sin generar otro sobre.

## Rewrap

`OracleTransitRewrap --batch N` acepta 1–1000 filas. Selecciona metadatos de wrappers por debajo del destino, cambia cada fila con compare-and-set de revisión y versión, y confirma individualmente. La versión de cada fila confirmada funciona como checkpoint durable. Tras un fallo, repetir el lote reanuda desde filas todavía pendientes. Después de un conflicto, volver a leer el estado vigente. La vista restringe selección a los metadatos y modificación al wrapper, versión y revisión. El BLOB, nonce, AAD, idempotencia y auditoría de decisión quedan intactos.

[Contrato de activación](CONTRATO-ACTIVACION.md) · [ADR-016](../../architecture/ADR-016-activacion-oracle.md)
