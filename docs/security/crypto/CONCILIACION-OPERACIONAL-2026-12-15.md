# Conciliación de evidencia operacional

Estado integral **NO APTO**. Los originales PROGRESO-OPERACIONAL-2026-12-15.md y .json se conservan. La revisión local recalculó las once huellas declaradas y las dieciséis huellas y tamaños de piezas RMAN en ambas copias. Todas coinciden. Los inventarios Raft de ambas raíces coinciden y enlazan snapshot `fc7cc726c0e446828cc6c247edc0a553`, generación GEN-003, respaldo FULL_20261214_222815 y SCN inclusivo 2438191. Las dos raíces se encuentran en C: y falta acreditar independencia física e inmutabilidad.

La evidencia del canario `fae36fecce0a45fa9b99c58d5ad65b9a` vincula el snapshot y la KEK v1 con huellas iguales antes y después de la restauración. Los logs RMAN registran RESTORE y RECOVER completos para DBID 1139100350. El archivo post-recovery-validation.log pertenece a la etapa MOUNTED con ocho filas en v$recover_file. La apertura efectiva se acredita en post-resetlogs-validation.log, con READ WRITE, SCN 2439909, RESETLOGS_CHANGE# 2438193 y ninguna fila pendiente. Ese SCN posterior conserva un significado distinto del objetivo de recuperación 2438191.

CR-DR01 queda **PARTIAL**. Oracle recuperó el esquema del proveedor anterior y carece de CRYPTO_OWNER. No se ha acreditado recuperación del contenido Transit. El ORA-00600 de SMCO/MMNL y SHUTDOWN ABORT están documentados. El rearranque, validación de archivos y cierre consistente de Oracle DR siguen pendientes. La copia TAR de CRYPT19 tiene hash coincidente y requiere prueba de restauración.

Los reportes Surefire conservan 127 pruebas, cero fallos, cero errores y una omitida. Las pruebas históricas no se repitieron. La madurez de recuperación del vertical Transit permanece en nivel 1 hasta verificar su corpus. La recuperación de infraestructura y KEK v1 se reconoce como evidencia parcial adicional.

## Orden de ejecución autorizado

1. Completar Plan/Apply/Verify de CRYPTOPDB con controles de DBID, PDB, aislamiento y CLOSED. Separar migración y runtime, usar credenciales reutilizables externas con ACL y cuotas limitadas. Aplicar Flyway V1–V6 y auditoría de manera reconciliable.
2. Verificar login y permisos por identidad, denegaciones de DDL, UPDATE/DELETE, lectura directa por rewrap, ausencia de plaintext y rechazo de escritura cerrada. Repetir Apply y comprobar ausencia de duplicados.
3. Integrar Agent y backend en topología privada de laboratorio con TLS y cuentas restringidas. Verificar indisponibilidad de cada dependencia.
4. Someter a revisión el bootstrap de corpus sintético con raíz y configuración propias. Mantener la activación operativa cerrada.
5. Ejecutar CR-E01/02 y recuperar corpus Transit en destinos nuevos con respaldo coordinado, todas las versiones, hashes, RPO/RTO e independencia acreditada.

La aceptación de esta fase requiere evidencias de identidad y permisos efectivos. La presencia del código y de grants inventariados no satisface ese criterio.
