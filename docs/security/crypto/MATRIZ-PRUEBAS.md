# Matriz de pruebas del corte Transit

| ID | Hallazgo | Ejecución y criterio | Alcance |
|---|---|---|---|
| CR-J01 | H02/H06 | `TransitEnvelopeTest` y pruebas de transporte. Versiones, wrappers, límites, GCM, documento, AAD y datos alterados. | Java; sin Oracle real. |
| CR-J02 | H03 | `SignedActivationTest`. Bytes exactos, firma, clúster, snapshot, recuperación, fechas, tamaños, tipos, duplicados y esquema. | Java; firma de prueba aislada. |
| CR-J03 | H03/H05 | `OracleActivationFenceTest`. Digest, secuencia, KEK, estado y vencimiento. Cambio de manifiesto durante una operación rechaza el pin, incluso con igual KEK. | Java; comprobación en memoria. |
| CR-B01 | H02/H07 | `test-transit-contract.ps1` y `test-transit-java.ps1`. Clúster TLS desechable, data key de 256 bits con versión explícita, descifrado y rewrap, alcance de identidades. | OpenBao 2.7.3 real aislado, CLI y Java. |
| CR-B02 | H01 | `test-identity-contract.ps1`. AppRole y wrapping de un solo uso, renovación, sustitución, vencimiento y fallo cerrado. | OpenBao y Agent reales aislados. Spring Boot con emisor operativo pendiente. |
| CR-B03 | H01/H07 | Snapshot preliminar por Docker, permisos de backup, hash y revocación. Capacidades de aplicación, rewrap, rotación, respaldo y restauración. | Raft real aislado; sin respaldo Oracle asociado ni restauración. |
| CR-O01 | H03/H05/H07 | `07-test-closed-fence.sql`. Escritura cerrada rechazada, secuencia protegida, rollback, vista sin BLOB/nonce y grants de metadatos. | Oracle 19c real sin red; sin activación. |
| CR-O02 | H05 | `09-test-fence-contended.sql`. Sesión A retiene la fila cerrada y sesión B acaba en timeout/rollback. | Oracle 19c real sin red; dos sesiones, sin activación. |
| CR-J04 | H04/H08/H09 | Pruebas de transporte Java. Timeouts, límites de respuesta, errores sanitizados, concurrencia acotada y evento JFR de baja cardinalidad. | Contrato Java; registrar de forma separada del servidor real. |
| CR-E01 | H05/H06/H07 | Dos JVM, escritura y rotación coordinadas, cambio de bundle, revocación antes del commit, timeout, caída de OpenBao, token expirado, fallo Oracle después de DEK y reintento. Verificar versión persistida y rollback. | Bloqueado por activación y entorno integrado. |
| CR-E02 | H06/H07 | Escribir, leer, denegar antes de unwrap, rewrap de Oracle con claves históricas, comprobar igualdad de BLOB y nonce y persistencia sin texto claro. | Bloqueado por activación. |
| CR-DR01 | H03/H09 | Restaurar Raft y Oracle en volúmenes nuevos, verificar canarios, hashes, SCN, registros externos, RPO y RTO. | PARTIAL. Raft/KEK v1 y RMAN del proveedor anterior recuperados. Corpus Transit, independencia y RPO/RTO pendientes. |

Los resultados de ejecución y sus límites figuran en [evidencia](../../../evidence/crypto/HARDENING-2026-12-14.md). Los controles SEC-017–019/033 previos conservan su evidencia original. El vertical Oracle con Transit requiere sus propios resultados.
