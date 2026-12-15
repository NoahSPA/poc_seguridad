# Evaluación de madurez del corte Transit

Escala de esta evaluación. 0 indica ausencia, 1 diseño, 2 implementación, 3 verificación, 4 operación medible y 5 validación mediante recuperación, auditoría y mejora continua.

| Dimensión | Nivel | Base y prueba | Riesgo residual y acción |
|---|---:|---|---|
| Gestión de claves | 3 | CR-B01, generación explícita y rewrap TLS en OpenBao real aislado, 14/12/2026. | Repetir con inventario histórico tras restaurar. |
| Custodia | 2 | Consulta TLS confirma Shamir 3 de 5, 14/12/2026. GEN-003 consta como antecedente operativo. | Verificar integridad de ambas copias y desellado por custodios en el ensayo. |
| Identidad | 2 | CR-B02, renovación y reautenticación de Agent con aplicación y emisor restringidos en el laboratorio, 14/12/2026. | Completar reemplazo extremo a extremo con el emisor institucional y el AppRole vigente. |
| Autorización | 2 | HCL acotado y separación DBA. CR-B01 cubre AppRole criptográfico de prueba y rewrap. | Completar pruebas de cada identidad y autorización antes de unwrap en el vertical. |
| Criptografía | 3 | CR-J01 y CR-B01, Java y API real, 14/12/2026. | Validar lectura histórica a partir de restauración. |
| Protección de datos | 2 | CR-O01 y CR-J02/03 comprueban rechazo, pin y persistencia cerrada, 14/12/2026. | Verificar el trayecto Oracle completo, incluido análisis del BLOB y auditoría. |
| Resiliencia | 2 | Límites, circuitos y fencing implementados. | Ejecutar escenarios CR-E01 con dos instancias y fallos reales. |
| Observabilidad | 2 | Catálogo de resultados y sensores JFR de cardinalidad limitada. | Medir latencia y disponibilidad en operación. Reconciliar vigencia de identidad y continuidad sin credenciales. |
| Recuperación | 1 | CR-DR01 PARTIAL. Raft/KEK v1 y RMAN del proveedor anterior recuperados, con huellas cotejadas el 15/12/2026. | Recuperar corpus Transit, acreditar independencia, medir RPO/RTO y validar rearranque de Oracle DR tras ABORT. |
| Automatización | 2 | Scripts de respaldo, contrato Transit y prueba Oracle. | Ejecutar con destinos independientes y cubrir fallos de operador. |
| Trazabilidad | 3 | Matriz CR, comandos, entorno y huellas en la evidencia del 14/12/2026. | Vincular evidencias de recuperación con el acta firmada. |
| Mantenibilidad | 2 | ADR-016, contratos, comandos y pruebas reproducibles. | Repetir la operación con otro integrante. |

[Ejecución](../../../evidence/crypto/HARDENING-2026-12-14.md) · [Observatorio](http://localhost:4173/#/criptografia)

