# Informe ejecutivo del hardening Java y OpenBao Transit

**Decisión operativa · NO-GO para escrituras protegidas.** El backend y Java contra OpenBao 2.7.3 desechable pasaron pruebas reales. Oracle 19c aislado rechazó escrituras con pin cerrado y verificó contención entre dos sesiones. La recuperación conjunta sigue pendiente y el pin de prueba permaneció cerrado.

| Hallazgo | Severidad | Corrección | Prueba | Resultado y alcance | Evidencia |
|---|---|---|---|---|---|
| H01 | Alta | Agent AppRole, publicador con wrapping, sink reemplazable y permisos de renovación | CR-B02, CR-J04 | **PASS** en laboratorio. **BLOCKED** despliegue y ciclo completo con el emisor operativo. | [Identidad](../../../evidence/crypto/openbao/identity-and-snapshot-hardening.json) |
| H02 | Alta | Versión explícita y concordancia estricta con el wrapper y la respuesta de 2.7.3 | CR-J01, CR-B01 | **VERIFIED** con Java contra OpenBao real aislado. | [Contrato Transit](../../../evidence/crypto/openbao/TRANSIT-JAVA-CONTRATO.md) |
| H03 | Crítica | Ed25519 v2, raíz externa, pin por digest y secuencia durable | CR-J02, CR-O01 | **PASS** en Java y para cierre Oracle. **BLOCKED** aceptación de recuperación y firma operativa. | [Evidencia](../../../evidence/crypto/HARDENING-2026-12-14.md) |
| H04 | Media-alta | Tokens leídos por operación, límites, limpieza de arreglos y rechazo de trazas inseguras | CR-J04 | **PASS** para límites y diagnósticos sanitizados. Copias internas de la JVM permanecen como riesgo residual. | [Transporte](../../../evidence/crypto/openbao/TRANSIT-JAVA-CONTRATO.md) |
| H05 | Crítica | Lock Oracle compartido, pin exacto y rollback; llamadas Transit fuera de la transacción de escritura | CR-J03, CR-O01/02, CR-E01 | **PASS** para cierre y contención. **BLOCKED** escrituras activas, dos JVM y rotación junto con Oracle/OpenBao. | [Evidencia Oracle](../../../evidence/crypto/HARDENING-2026-12-14.md#oracle-19c-real) |
| H06 | Alta | AES-256-GCM, AAD de documento/versión, wrapper y límites estrictos | CR-J01, CR-B01, CR-E02 | **PASS** para JCA y contrato. **BLOCKED** flujo del documento Oracle recuperado. | [Evidencia Java/OpenBao](../../../evidence/crypto/openbao/TRANSIT-JAVA-CONTRATO.md) |
| H07 | Alta | Rewrap exclusivo, vista sin BLOB ni nonce, lotes, checkpoints por fila y CAS | CR-B01, CR-O01, CR-E02 | **PASS** para rewrap Transit y privilegios Oracle. **BLOCKED** el rewrap integrado y el ensayo de recuperación histórica. | [Matriz](MATRIZ-PRUEBAS.md) |
| H08 | Alta | Clasificación sanitizada, conexión 2 s, solicitud 4 s, respuesta 64 KiB, concurrencia acotada y backoff | CR-J04, CR-E01 | **PASS** en transporte local. **NOT EXECUTED** pérdida de OpenBao y de identidad durante escritura real en Oracle. | [Evidencia Java](../../../evidence/crypto/HARDENING-2026-12-14.md#backend-java) |
| H09 | Media-alta | Eventos JFR acotados, exportación agregada y madurez en Observatorio | CR-J04 | **PASS** exportación sintética y build. **NOT EXECUTED** medición operacional del vertical, RPO y RTO. | [Observatorio](../../../evidence/crypto/HARDENING-2026-12-14.md#observatorio-y-despliegue-opcional) |
| Respaldo | Alta | Snapshot Local/Docker, verificación de hash, inventario y revocación | CR-B03, CR-DR01 | **PASS** para snapshot preliminar real Docker, hash y auto-revocación en laboratorio. **BLOCKED** respaldo coordinado y restauración. | [Evidencia](../../../evidence/crypto/HARDENING-2026-12-14.md#openbao-real) |

## Archivos y efecto de la intervención

| Archivos | Responsabilidad, cambio y límite |
|---|---|
| `OpenBaoTransit.java`, `TransitKeys.java`, `TransitPayload.java`, `TransitEnvelope.java` | Validan el contrato HTTP y el sobre, cierran la operación ante malformación o timeout y exponen eventos sin IDs de negocio. Preservan el formato de contenido histórico. CR-J01/04, CR-B01. |
| `SignedActivation.java`, `TransitConfiguration.java` | Vinculan aprobación v2, raíz Ed25519, inventario y clúster observado. La integridad física de la evidencia se verifica en custodia. CR-J02. |
| `OracleActivationFence.java`, `TransitDocumentStore.java`, `TransitDocumentController.java`, SQL `06` y `07`/ `09` | Comprueban el pin bajo bloqueo Oracle. El controlador devuelve una indisponibilidad genérica si la transacción falla. La rotación fuera del protocolo queda en la frontera de confianza. CR-J03, CR-O01/02. |
| `TransitRewrap.java`, `OracleTransitRewrap.java`, SQL `08` | Mantenimiento con destino aprobado, CAS y vista limitada. El avance se confirma por fila. Falta corroborar la recuperación de documentos reales de la PoC. CR-B01, CR-O01. |
| `app-agent.hcl`, políticas de emisor, renovación y respaldo, `publish-app-secret-id.ps1`, `agent.compose.yaml`, `transit.yaml` | Separan credenciales, montajes y conectividad. El flujo operativo depende del emisor delegado y de una PDB preparada. CR-B02 y validación estructural de Compose. |
| `save-snapshot.ps1` y pruebas PowerShell | Clasifican preliminar y candidato, verifican copias y limitan publicación del inventario a resultados consistentes. La independencia física y el respaldo Oracle se verifican en continuidad. CR-DR01. |
| `TransitOperationEvent.java`, `export-transit-metrics.mjs`, catálogo y vista criptográfica | Exponen por operación latencias y resultados agregados, versión y backoff. El catálogo conserva brechas de vigencia, continuidad y mediciones reales. CR-J04. |
| ADR-016, guía rápida, contratos, matrices y runbook | Definen configuración, transición y trazabilidad. El gate se reevalúa con evidencia del vertical recuperado. |

## Condición de aceptación

El equipo debe reunir la segunda copia independiente, un respaldo Oracle real enlazado al SCN y la evidencia conjunta de restauración con custodios. Solo entonces corresponde publicar una nueva aprobación v2, registrar su pin en Oracle y ejercer CR-E01/02. El clúster original se consultó en lectura. No se alteraron su estado operativo, KEK, tokens de administración ni volúmenes Raft.

[Auditoría](AUDITORIA-JAVA-OPENBAO.md) · [Evidencia](../../../evidence/crypto/HARDENING-2026-12-14.md) · [Recuperación](RUNBOOK-RECUPERACION.md)
