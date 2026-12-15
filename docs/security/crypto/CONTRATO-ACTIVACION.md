# Contrato de activación criptográfica v2

**Estado:** implementado en Java para la verificación de la aprobación. La activación operativa sigue pendiente de recuperación y de la autorización humana.

## Raíz de confianza y publicación

La autoridad independiente firma los bytes exactos del JSON del manifiesto con Ed25519. Conserva la clave privada y el registro de aprobaciones fuera de OpenBao, de Oracle y de la aplicación. Java recibe la clave pública Ed25519 en formato DER X.509 y la fija al iniciar. Un cambio de raíz exige distribuir otra clave pública por el canal autorizado y reiniciar el consumidor conforme al procedimiento de cambio.

La autoridad publica un único JSON con dos campos de texto, `manifest` y `signature`, en Base64 estándar. `manifest` contiene los bytes firmados. `signature` representa exactamente 64 bytes. Preparar el archivo en el directorio de destino y sustituirlo mediante un renombre atómico del mismo sistema de archivos. Montar el directorio en solo lectura para el consumidor. Un bind mount a un archivo individual puede conservar la referencia anterior después de un renombre. La aplicación rechaza archivos ausentes, incompletos o incompatibles.

El bundle tiene un máximo de 24 576 bytes. El manifiesto firmado admite hasta 16 384 bytes. El lector rechaza campos desconocidos o duplicados, tokens posteriores al JSON, tipos incorrectos y esquemas distintos de v2. La firma se verifica antes de interpretar el manifiesto. La aprobación identifica los bytes interiores por SHA-256.

## Contenido firmado

| Campos JSON | Validación |
|---|---|
| `manifestVersion`, `state` | Entero 2 y estado `ACTIVE`. |
| `environment`, `managerId`, `clusterId` | Valores esperados por el despliegue. La aprobación operativa compara `clusterId` con el clúster observado por HTTPS validado. |
| `mount`, `keyAlias`, `keyVersion` | `transit`, `unijud-reservados` y versión entera positiva de 32 bits. |
| `sealGeneration`, `snapshotId`, `snapshotSha256` | Valores fijados para la aprobación por el inventario independiente. SHA-256 hexadecimal en minúsculas. |
| `backupCopies` | Entre dos y ocho objetos. Cada objeto contiene `copyId`, `storageDomain` y `verificationEvidenceId`. Cada uno de estos valores debe ser único en su campo dentro de la lista. |
| `oracleBackupId`, `oracleScn` | Referencia del respaldo Oracle real y SCN como entero positivo de 64 bits. |
| `canaryId`, `restoreEvidenceId`, `restoreResult` | Referencias de canario y evidencia de recuperación, y resultado `PASSED`. |
| `verifiedAt`, `issuedAt`, `expiresAt` | Instantes ISO-8601 representables con precisión de microsegundos en Oracle. Verificación anterior o igual a emisión, emisión anterior o igual al instante actual y expiración futura. El intervalo entre verificación y expiración admite un máximo de 30 días. |
| `approvalId`, `sequence`, `signerId` | Referencia de aprobación, secuencia entera positiva de 64 bits y firmante esperado por el despliegue. |
| `custodians` | Entre tres y cinco identificadores distintos. |

Cada identificador tiene de 1 a 128 caracteres, empieza con un carácter alfanumérico ASCII y solo admite caracteres alfanuméricos ASCII, punto, subrayado, dos puntos o guion.

## Emisión, revocación y recuperación

1. Cerrar escrituras bajo el bloqueo de la fila de control Oracle. Antes de cualquier rotación administrar el cierre con esa misma fila, para serializarlo con las solicitudes de escritura en curso.
2. Verificar de manera independiente la existencia, integridad, inmutabilidad e independencia física de las copias con evidencia por dominio de almacenamiento. Confirmar respaldo Oracle y SCN, recuperación del snapshot en infraestructura aislada, generación de custodia correspondiente y recuperación del canario y del contenido sintético. Registrar responsables, fecha UTC y artefactos de evidencia.
3. Usar el registro independiente para asignar una secuencia estrictamente creciente. La autoridad valida las evidencias y firma el manifiesto. Los identificadores en el manifiesto vinculan las evidencias que revisó la autoridad. El control Java valida el contrato y la firma.
4. Configurar los valores esperados desde el inventario aprobado, publicar el bundle y registrar en la fila de control Oracle la secuencia, el digest exacto, la versión y la expiración. Solo la identidad de operación autorizada puede habilitar esa aprobación. Java y Oracle deben coincidir para persistir.
5. Revocar cerrando la fila en Oracle bajo el mismo bloqueo y registrar la decisión en la custodia independiente. Conservar la secuencia máxima. Una aprobación nueva requiere una secuencia mayor. Si se recupera Oracle desde un respaldo, reconciliar la secuencia y revocaciones contra el registro externo y mantener el control cerrado hasta emitir la aprobación correspondiente a esa recuperación.

La vigencia depende de un reloj UTC correcto. La coincidencia entre nombres de dominios y copias exige verificación operativa independiente. La firma por sí sola acredita los bytes y la autoridad de emisión. La secuencia solo protege frente a retroceso cuando se aplica el control durable Oracle y se contrasta con el registro independiente después de una restauración.

## Configuración y migración

Configurar `unijud.transit.environment`, `manager-id`, `cluster-id`, `signer-id`, `seal-generation`, `snapshot-id` y `snapshot-sha256` bajo el prefijo `unijud.transit.`. `public-key` apunta a la clave DER y `manifest` al bundle v2. Retirar la configuración `signature`. Mantener el control Oracle cerrado durante la migración y descartar la activación v1. El cambio afecta la aprobación de escrituras y rewrap. El formato del contenido ya cifrado conserva su versión.

Las pruebas `SignedActivationTest` usan firmas efímeras y validan el rechazo de bundles inválidos. Los controles de persistencia, revocación concurrente y recuperación operativa requieren sus propias evidencias.
