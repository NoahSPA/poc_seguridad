# Plan de remediación

| Orden | Alcance | Responsable y criterio de salida |
|---|---|---|
| 1 | H02, H04, H06, H08 | Desarrollo verifica Java 25, JCA, límites y contrato TLS de la imagen fija. QA registra cada fallo esperado y distingue fixtures de servicios reales. |
| 2 | H03, H05, H07 | Seguridad y DBA revisan contrato v2, pin y privilegios. QA verifica rechazo cerrado y prueba el protocolo en sesiones concurrentes. |
| 3 | H01 y ACL | Operaciones verifica emisión delegada, entrega envuelta, renovación y sustitución. La identidad de respaldo y la de restauración se ejercen en laboratorio. |
| 4 | Recuperación | Custodios y DBA enlazan dos copias independientes, snapshot, respaldo Oracle/SCN, restauración conjunta y canarios. |
| 5 | Gate y vertical UC-03 | Seguridad aprueba v2 tras el ensayo. QA prueba denegación, escritura, lectura, revocación, rewrap y auditoría en el flujo real. |
| 6 | H09 | Operaciones registra disponibilidad, latencias y errores agregados. El Observatorio publica evidencia fechada y madurez por control. |

El gate mantiene NO-GO para escrituras durante los pasos 1 a 4. UC-02 y UC-07 son dependencias inmediatas del vertical. Los criterios de UC-01 y UC-04–06 conservan sus gates existentes. [Plan maestro](../../IMPLEMENTATION-PLAN.md)
