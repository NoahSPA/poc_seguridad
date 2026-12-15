# Evidencia de progreso operacional — UNIJUD / PoC de seguridad

**Fecha de corte:** 15 de diciembre de 2026 (UTC; jornada iniciada el 14 de diciembre en America/Santiago).  
**Repositorio:** `C:\Projects\CAPJ\PoC_Seguridad`  
**Destino sugerido:** `evidence/crypto/PROGRESO-OPERACIONAL-2026-12-15.md`  
**Estado integral:** `NO APTO` para activación operativa; continuidad integral `PARTIAL`.  
**Alcance:** laboratorio con datos sintéticos, Angular 22+, Spring Boot 4, Oracle 19c y OpenBao Transit.

## 1. Propósito y procedencia

Entregar a Codex un punto de continuación verificable del trabajo operacional realizado por el operador en PowerShell/Docker durante la sesión de recuperación. Complementa, no reemplaza, `evidence/crypto/HARDENING-2026-12-14.md`, la matriz de pruebas y los contratos vigentes.

Este documento consolida salidas de consola compartidas, archivos de texto de la sesión y antecedentes de pasos anteriores. No es una firma de aceptación, una aprobación v2 ni una nueva ejecución de pruebas. Los archivos ubicados en C: corresponden a la estación del operador: Codex debe comprobar su existencia, contenido y huellas antes de incorporar resultados al Observatorio. Los datos históricos cuya salida original no está incluida en los adjuntos disponibles se identifican como antecedentes de sesión y requieren cotejo local. No se incluyen secretos, tokens, shares, DEK en claro, contraseñas ni claves privadas.

Estados: `PASS` = comprobación puntual observada o documentada con alcance explícito; `PARTIAL` = evidencia incompleta respecto al criterio integral; `FAIL` = ejecución con error; `BLOCKED` = requisito no satisfecho; `PENDING` = sin prueba concluida. Ningún PASS parcial acredita por sí solo una aprobación operativa.

## 2. Resumen ejecutivo

| ID local | Hito | Estado | Alcance |
|---|---|---|---|
| OP-01 | Custodia GEN-003 | PASS | Ceremonia simulada en una estación; no independencia humana acreditada |
| OP-02 | Respaldo Raft coordinado candidato | PASS | Dos copias locales, hash registrado; no independencia física |
| OP-03 | Restauración OpenBao y recuperación de KEK v1 | PASS | Destino aislado, canario criptográfico |
| OP-04 | Respaldo RMAN de UNIJUD | PASS | Ocho piezas cotejadas; ARCHIVELOG |
| OP-05 | Restauración RMAN y apertura CDB/PDB | PASS | Destino nuevo; no corpus Transit |
| OP-06 | Apagado consistente Oracle DR | FAIL | ORA-00600 SMCO/MMNL |
| OP-07 | Apagado excepcional Oracle DR | PASS | SHUTDOWN ABORT; rearranque pendiente |
| OP-08 | Copia preventiva y arranque CRYPT19 | PASS | Inventario TAR y reapertura; no restauración del TAR |
| OP-09 | Objetos y grants directos CRYPTO_OWNER | PASS | 14 objetos válidos, dos triggers habilitados, fence CLOSED |
| OP-10 | Autenticación y catálogo judicial CRYPTOPDB | BLOCKED | Cuentas NONE, sin tablas judiciales ni auditoría |
| OP-11 | Integración backend/Agent/Oracle/OpenBao | PENDING | Identidades reales y ruta de negocio |
| OP-12 | Corpus, rotación, rewrap y recuperación integral | BLOCKED | Bootstrap y evidencias pendientes |
| OP-13 | Activación firmada v2 | BLOCKED | Independencia y autorización no acreditadas |

## 3. Inventario de infraestructura y estado al cierre

| Componente | Identidad | Estado observado |
|---|---|---|
| Oracle original | `unijud-oracle`, SID UNIJUD, PDB UNIJUDPDB, DBID 1139100350 | Operativo, ARCHIVELOG; volumen `unijud-poc_oracle_data` |
| Oracle DR | `unijud-oracle-dr`, DB_UNIQUE_NAME UNIJUDDR, mismo DBID de origen | Detenido tras ABORT; volumen `unijud-oracle-dr_data` conservado; network none |
| Oracle criptográfico | `unijud-crypto-oracle-20261213`, SID CRYPT19, PDB CRYPTOPDB, DBID 2645338438 | OPEN/ACTIVE, READ WRITE, NOARCHIVELOG; network none, 3 GiB RAM, 2 CPU, shm 1 GiB |
| OpenBao original | `unijud-crypto-poc-openbao-1` | Operativo, Raft single-node, TLS, sin puertos publicados |
| OpenBao DR | `unijud-dr-7618eadc-openbao-dr-1` | Restaurado, activo y aislado según sesión |
| Backend original | `unijud-app` (nombre reportado anteriormente) | Detenido durante el ensayo; verificar estado actual |
| Frontend / observatorio | `unijud-poc-frontend-1` / `unijud-poc-observatory-1` | Activos durante los inventarios Docker |

Imagen Oracle local: `sha256:2df7530ac81566f8659e13d41fda029e5c08a983147e5b372b173476a74ab62e` (Enterprise 19.3). Imagen OpenBao fijada: `quay.io/openbao/openbao:2.7.3@sha256:ba4b133eb9586630024e71a617e66f37f29cc3534cdd46a6233e098ceded8dc9`. No confundir identidad del clúster restaurado con independencia de infraestructura. No se ha demostrado HA multinodo.

Directorios de trabajo (externos a Git):

- `C:\UnijudPocSeguridad\GEN-003` — artefactos de custodia; acceso exclusivo de los responsables.
- `C:\UnijudPocSeguridad\DR\unijud-dr-7618eadc` — raíz DR (en adelante `$drRoot`).
- `C:\UnijudBackupPrincipal` y `C:\UnijudBackupSegundario` — copias en la misma unidad C:, no dominios de fallo independientes.

## 4. Custodia y gestor de claves (OP-01 a OP-03)

Antecedentes de sesión a cotejar localmente:

- Shamir: cinco custodios, umbral tres; envelopes PGP individuales. Generación vigente GEN-003, finalización confirmada con `complete=true` en verificación del custodio 05. GEN-001 tuvo exposición accidental de material de custodia; se pasó a GEN-002 y luego a GEN-003 tras indisponibilidad de una passphrase. No reutilizar material histórico como custodia vigente; no destruir material necesario para respaldos históricos sin evaluación formal.
- Custodios simulados en una estación: no se acredita separación real de personas, equipos ni almacenamiento.
- Clúster `313785c5-15d2-33f0-2fb6-b171fba44e85`, mount `transit`, alias `unijud-reservados`, AES-256-GCM96, versión KEK 1, no exportable, sin plaintext backup, sin eliminación habilitada; sin rotación automática. Verificar metadata actual con identidad restringida.
- Políticas separadas para app, backup, restore, rewrap, rotation y auto-revocación. AppRole preparado con SecretID de uso único y TTL 5 min, token service TTL 5 min y max TTL 15 min sin política default. La integración del backend con AppRole/Agent original sigue pendiente.
- El token root de bootstrap no debe emplearse en runtime. Hubo una invocación histórica que pasó un token como argumento de Docker; tratarlo como potencialmente expuesto. Acreditar administración delegada y revocación/ reconciliación de identidades restauradas bajo autorización; no copiar el token ni inspeccionar secretos indiscriminadamente.

### 4.1. Snapshot candidato

| Campo | Valor reportado |
|---|---|
| Snapshot ID | `fc7cc726c0e446828cc6c247edc0a553` |
| SHA-256 | `861b1adc09ac7ef24ebbd7004017791ec6ad6bde44606c55a6f90ab2930d7593` |
| Tamaño | 47641 bytes |
| Fecha UTC | 2026-12-15T01:38:46.1365267Z |
| Generación | GEN-003 |
| Oracle backup ID | FULL_20261214_222815 |
| SCN objetivo inclusivo | 2438191 |
| Estado original de inventario | COORDINATED_CANDIDATE; restore/activation PENDING |

Archivos esperados en ambas raíces de backup: `<snapshotId>.snap` y `<snapshotId>.inventory.json`. Recalcular hash de ambas copias. Conservar el inventario original de candidato sin editar; registrar la restauración en evidencia separada.

### 4.2. Restauración y canario

Se preparó un OpenBao DR con TLS propio, volúmenes Raft/audit nuevos y red interna distinta. Se restauró el snapshot en el destino aislado; se reinició y desbloqueó con custodios 02, 03 y 05 de GEN-003. Hubo una intervención manual de recuperación de peers Raft (antecedente: SHA-256 de prebackup `50b87137af8f2ff527230d82ae2b26c7cc90533a0e7a7d826bcd9e99637fe00f`). La instancia quedó inicialmente sin actividad por una discrepancia entre el dispositivo de auditoría restaurado y la configuración declarativa; los logs muestran ambas descripciones. Se alineó la descripción a `Auditoria criptografica UNIJUD`, se reinició y se recuperó el estado activo. El original siguió activo. Verificar el runbook antes de repetir; no automatizar force-restore sobre origen.

| Campo | Valor reportado |
|---|---|
| Canario ID | `fae36fecce0a45fa9b99c58d5ad65b9a` |
| Hash archivo canario | `ad0671bb4ea1a37245a64c64a250696a21b979cb4237024f493866fdd82e0133` |
| Hash esperado DEK cruda (solo huella) | `cee115eca37e238a9d35d5be04b25beba9973f834c7bc354241fdbb35ffe8893` |
| Resultado de recuperación reportado | PASSED, 2026-12-15T02:22:52.6839798Z |
| Evidencia de recuperación | `$drRoot\canary-recovery-evidence.json` |
| SHA-256 de evidencia | `2d29745030b9c2b275b7baff537747311bd1879c7e680e4be478ede2c52f1733` |

El canario se generó después del snapshot usando KEK v1, se descifró en el destino con identidad temporal de aplicación y se comparó la huella; se reportó revocación posterior del token temporal. Esto demuestra disponibilidad de la misma KEK, no recuperación de un documento de negocio, ni canarios de múltiples versiones. La evidencia final local debe cotejarse (no está adjunta como JSON original en este informe).

## 5. Respaldo y recuperación Oracle original (OP-04 / OP-05)

Primero se generó un respaldo consistente en NOARCHIVELOG (`BASE_20261214_222004`). Se configuró FRA de 12 GiB y ARCHIVELOG; luego se produjo el respaldo final `FULL_20261214_222815`. Ocho piezas cotejadas entre origen y dos copias locales:

| Pieza | Bytes |
|---|---:|
| autobackup_c-1139100350-20261215-01.bkp | 18841600 |
| backup_075a0ra3_1_1.bkp | 145561088 |
| backup_085a0ra4_1_1.bkp | 1241030656 |
| backup_095a0ra8_1_1.bkp | 498737152 |
| backup_0a5a0ra9_1_1.bkp | 579657728 |
| backup_0b5a0raa_1_1.bkp | 8704 |
| controlfile_0d5a0rad_1_1.bkp | 18808832 |
| spfile_0c5a0rac_1_1.bkp | 114688 |

Rutas: `C:\UnijudBackupPrincipal\oracle\FULL_20261214_222815` y `C:\UnijudBackupSegundario\oracle\FULL_20261214_222815`. Consultar `sha256.csv` por pieza. Evidencia original `oracle-recovery-evidence.json`, SHA-256 `87cbf794947186b636c9fa91f9ec1ace74753f458ab9189c09a80ca92205dbb5`. Su `restoreValidation=PASSED` no es equivalente a restauración real: conserva `restoreResult=PENDING` como registro previo al ensayo. No sobrescribir. RMAN encryption nativo no habilitado; proteger los archivos y revisar cifrado en reposo de los respaldos.

### 5.1. Corte de recuperación

- DBID 1139100350; 11 datafiles. Checkpoint origen CDB 2438183, PDB 2438185, seed 2149586 (antecedentes de sesión).
- Redo archivado: secuencia 9 [2357514, 2438101), 10 [2438101, 2438171), 11 [2438171, 2438192).
- Objetivo inclusivo 2438191. RMAN `SET UNTIL SCN 2438192` (límite exclusivo).
- Destino `unijud-oracle-dr`, volumen nuevo, backup montado solo lectura, sin red; no monta volumen original. PFILE propio, `db_unique_name=UNIJUDDR`.
- Restauración de controlfile, mount y catálogo de las piezas relocadas. Los paths originales quedaron EXPIRED; las copias recuperadas quedaron disponibles. Los avisos de catalogación de archivos no RMAN no implican fallo de las piezas.
- RESTORE DATABASE / RECOVER DATABASE completados según sesión; se aplicó secuencia 11. Apertura `RESETLOGS` y validación de headers, CDB y PDB. SCN posterior a apertura reportado 2439909, resetlogs_change# 2438193, nueva incarnación 3, sin filas en `v$recover_file`. Los SCN posteriores a apertura no sustituyen el punto objetivo.

### 5.2. Artefactos posteriores a restauración

Directorio `$drRoot\oracle\evidence`:

| Archivo | SHA-256 registrado |
|---|---|
| restore-recover-database.log | ea4c1f3e6b3dd397543dd75b60bf05f136fd1927a1d90c4d77f20bcece8d1580 |
| post-recovery-validation.log | 95eede0deeb28ee947a082b15c457a3b56ca31c8e4c1765f511cdb8ad7a0f91f |
| evidence-sha256.csv | Inventario regenerado después del apagado; cotejar localmente |
| schema-migration-inventory.log | Tablas y Flyway V1–V6 |
| crypto-owner-inventory.log | No existen esquemas CRYPTO_* en el Oracle recuperado |

Los hashes de los dos primeros archivos se volvieron a observar en el inventario de consola. Codex debe revisar contenidos antes de registrar PASS integral.

### 5.3. Límite de la recuperación

Se recuperaron dos filas de `UNIJUD_APP.DOCUMENTO_RESERVADO`: versión KEK `V1`, nonce RAW(12), DEK envuelta RAW(40), ciphertext de 83 bytes cada una (antecedente de sesión). Corresponden al contrato anterior `EnvelopeCrypto`/`KeyProvider`, no a `TransitDocumentStore`. No se ha acreditado su descifrado. `CRYPTO_OWNER` no existe en Oracle original ni en Oracle DR. La restauración RMAN demuestra infraestructura y consistencia del respaldo anterior, no recuperación de contenido Transit.

## 6. Incidencia de apagado Oracle DR (OP-06 / OP-07)

`SHUTDOWN IMMEDIATE` falló dos veces. El alert log muestra:

- 2026-12-15 02:45–02:52 UTC: proceso SMCO, incidente 905, ORA-00600 `[ksb_shut_detached_process3]`.
- 02:51 UTC: VKTM detectó desviación temporal hacia adelante; no se establece causalidad.
- 02:54–02:59 UTC: proceso MMNL, incidente 97, mismo ORA-00600.
- También se observó tempfile ausente y recreación iniciada por Oracle al abrir PDB. Verificar estado tras rearranque; no confundir tempfile con datafile permanente.
- 03:03 UTC: `SHUTDOWN ABORT` confirmado con `ORACLE instance shut down.`, ausencia de PMON/SMON/MMNL en comprobación y `docker stop` exitoso. Luego `Status=exited Running=false`, volumen presente.

Evidencias: `$drRoot\oracle\evidence\alert-shutdown-error.log`, `shutdown-dr-retry.log`, `shutdown-abort.log`, inventario SHA-256. Trazas ADR permanecen en volumen DR; se listaron incidentes 905, 97, 41, no se acredita exportación íntegra de todas las trazas. Pendiente: arranque con recuperación de instancia, comprobación de PDB, datafiles/tempfiles, integridad y cierre consistente. No atribuir a bug específico ni afirmar RTO operativo cerrado.

## 7. Laboratorio CRYPT19 (OP-08 / OP-09)

El informe de hardening identificó un tercer Oracle dedicado, distinto de UNIJUD. Se encontró detenido, sin volúmenes, con datafiles en capa escribible (4 692 705 280 bytes de writable layer). No eliminar/recrear el contenedor. Se detuvo Oracle DR para liberar memoria y se configuró CRYPT19 con 3 GiB memoria, 3 GiB memory-swap, 2 CPU y network none.

Se revisaron scripts instalados. `runOracle.sh.orig` línea 233 elige reutilización cuando existe `.CRYPT19.created` y el directorio `oradata/CRYPT19`; la rama alternativa elimina archivos y ejecuta DBCA. Se verificaron ambos requisitos antes del arranque y se preservó una copia TAR.

| Campo copia preventiva | Valor observado |
|---|---|
| Ruta | `$drRoot\crypto-lab-backup\CRYPT19_oradata_20261215_001920.tar` |
| Bytes | 4316836352 |
| SHA-256 | fbfbf2313be3ad08a5de7041aa0e48834b12b97c47b7f435a57c197318b4c9cf |
| Entradas | 35 |
| UTC | 2026-12-15T03:20:46.1467832Z |
| Resultado | ARCHIVE_INVENTORY_PASSED |

Se comprobó nuevamente el hash antes de `docker start`; SQLPlus devolvió exit 0, instancia CRYPT19 OPEN/ACTIVE, DBID 2645338438, PDB CRYPTOPDB READ WRITE, PDB$SEED READ ONLY. La copia TAR no es RMAN, no está probada por restauración y no demuestra cierre limpio previo ni independencia física.

### 7.1. Objetos y activación

14 objetos de CRYPTO_OWNER en VALID: 3 tablas (`CRYPTO_CASO`, `CRYPTO_DOCUMENTO`, `CRYPTO_ACTIVACION`), 2 triggers (`CRYPTO_ACTIVACION_MONOTONA`, `CRYPTO_DOCUMENTO_ACTIVACION`), vista `CRYPTO_REWRAP_METADATA`, 7 índices y 1 LOB. Ambos triggers ENABLED. Fence: fila id=1, estado CLOSED, secuencia 0, versión y expiración nulas. Documentos Transit: 0. Vinculaciones: 0. Tablas judiciales UNIJUD_APP: 0.

### 7.2. Grants directos observados

| Identidad | Objeto | Privilegio |
|---|---|---|
| UNIJUD_APP | CRYPTO_CASO | SELECT |
| UNIJUD_APP | CRYPTO_DOCUMENTO | SELECT, INSERT |
| UNIJUD_APP | CRYPTO_ACTIVACION | SELECT |
| CRYPTO_REWRAP | CRYPTO_ACTIVACION | SELECT |
| CRYPTO_REWRAP | CRYPTO_REWRAP_METADATA | SELECT |
| CRYPTO_REWRAP | CRYPTO_REWRAP_METADATA | UPDATE únicamente DEK_ENVUELTA, REVISION, VERSION_KEK |

Seis grants de tabla, tres de columna; los seis grants de objeto no son delegables. Sin grants directos de sistema o roles para las tres cuentas; sin grants de sistema/roles a PUBLIC ni de tabla sobre CRYPTO_OWNER a PUBLIC según consultas. Esto acredita inventario, no pruebas de acceso con identidad real.

### 7.3. Autenticación y cuotas (último estado comprobado)

| Cuenta | AUTHENTICATION_TYPE | Cuota USERS | Tablas propias |
|---|---|---|---:|
| CRYPTO_OWNER | NONE | 32 MiB, usados 0.75 MiB | 3 |
| CRYPTO_REWRAP | NONE | Sin cuota registrada | 0 |
| UNIJUD_APP | NONE | Sin cuota registrada | 0 |

Sin AUDIT_OWNER, AUDIT_WRITER, AUDIT_READER en inventario de esquemas no Oracle; PDBADMIN existe. SYSTEM/SYSAUX/UNDOTBS1/TEMP/USERS online. No CREATE SESSION efectivo acreditado para las cuentas runtime. No se modificó autenticación ni privilegios al cierre.

Evidencias en `$drRoot\crypto-lab-review`: `startup-validation.log`, `privileges-validation.log`, `accounts-validation.log` y scripts de arranque extraídos. No incorporar password files ni directorios de datos al repositorio.

## 8. Hallazgos de código y aprovisionamiento

Dos caminos distintos: legacy `ReservedDocumentStore`/`EnvelopeCrypto` con RAW(40), límite 1 MiB; Transit `TransitDocumentStore`/`TransitEnvelope` con wrapper textual, UUID documental, límite 10 MiB y esquema CRYPTO_OWNER. La API Transit es optativa (`unijud.transit.enabled=true`), ruta `/api/v1/causas/reservadas/version-documental`, GET/POST. Controlador comprueba política, posesión, escritor explícito, idempotencia y auditoría previa a entrega o escritura. El código contiene el pin Oracle, control de expiración y comprobación de aprobación; su presencia no acredita una prueba E2E.

Los DDL manuales `sql/crypto-poc/01-create.sql`, `02-grants.sql`, `06-activation-fence.sql`, `08-rewrap-metadata.sql` se aplicaron previamente en CRYPTOPDB. No reaplicar a ciegas. El owner no necesita login de rutina. El backend necesita catálogo y auditoría en la misma PDB según `docs/crypto/oracle-transit.md`.

Incompatibilidades actuales verificadas en `docker/oracle/setup/01_poc_users.sh`: PDB fija UNIJUDPDB; creación con cuota ilimitada; CONNECT/RESOURCE; manejo de ORA-01920 que ignora usuarios existentes sin reconciliar autenticación; faltantes de archivos de secretos provocan salida 0. No ejecutar sin adaptar. `application-oracle.yaml` usa datasource UNIJUD_APP y Flyway `classpath:db/migration-oracle`; no se ve una identidad Flyway diferenciada en ese fragmento. `docker/compose/transit.yaml` exige URL de laboratorio, deshabilita seed legacy y monta config, aprobación, CA y sink en solo lectura. Revisar redes base/overlay efectivas, no asumir que el compose queda aislado. `db/audit/schema-oracle.sql` define tres tablas de auditoría/delegación y sus índices. Verificar `AuditProvisioning` antes de asignar grants.

## 9. Matriz de pruebas: actualización propuesta para Codex

Los PASS históricos siguientes se atribuyen al informe `HARDENING-2026-12-14.md`, no a reejecuciones de esta sesión. Ese informe registra 127 pruebas Java: 126 aprobadas, 1 omitida, 0 fallos/errores. La omisión es optativa de rendimiento. No actualizar cifras sin leer los reportes.

| ID | Estado propuesto | Límite |
|---|---|---|
| CR-J01 | PASS histórico | Contrato Java, sin Oracle real |
| CR-J02 | PASS histórico | Firma efímera de prueba, no autorización operativa |
| CR-J03 | PASS histórico | Fence en memoria |
| CR-J04 | PASS histórico | Transporte/JFR, no servicio integrado |
| CR-B01 | PASS histórico | OpenBao desechable real, contrato Java |
| CR-B02 | PASS histórico | AppRole/Agent aislado; runtime original pendiente |
| CR-B03 | PASS histórico + evidencia candidata adicional | Raft e integridad; no independencia de copias |
| CR-O01 | PASS histórico | DDL, cierre, privilegios, rollback; inventario actual coincide |
| CR-O02 | PASS histórico | Concurrencia de dos sesiones, sin activación |
| CR-E01 | BLOCKED | Dos JVM, coordinación de escritura/rotación y fallos pendientes |
| CR-E02 | BLOCKED | Ruta de negocio real, rewrap, BLOB/nonce y denegaciones pendientes |
| CR-DR01 | PARTIAL | Raft, canario v1 y RMAN legacy recuperados; falta corpus Transit, todas las versiones, independencia, RPO/RTO y reconciliación operacional |

No publicar una aprobación, ni elevar el veredicto NO APTO por contar hitos completados.

## 10. Continuación para Codex (orden recomendado)

1. **Inventario / Plan:** verificar artefactos locales y hashes de sección 11, Git HEAD y cambios locales; revisar contratos y skills. No sobreescribir trabajo del operador. Confirmar fence CLOSED y DBID de cada destino. Registrar discrepancias.
2. **Aprovisionamiento:** crear orquestador PowerShell 7.4+ Plan/Apply/Verify, con Plan predeterminado y autorización para Apply. Configurar credenciales separadas y cuotas acotadas; owner crypto sin login; CREATE SESSION solo cuando corresponda. Reusar credenciales válidas en reaplicación. Separar migraciones de runtime según arquitectura real. Provisionar Flyway y auditoría solo en destino validado, sin fixtures legacy. Verificar identidad, permisos positivos y negativos y ausencia de cambios en originales.
3. **Integración aislada:** preparar un despliegue de laboratorio diferenciado con red interna sin puertos publicados; evaluar traslado futuro a volumen persistente mediante procedimiento probado. Mantener instancias original y DR aisladas. AppRole/Agent, TLS con hostname/CA, configuración y secretos fuera de Git. No emplear root para runtime. Verificar fallos de Oracle/OpenBao/auditoría y permisos efectivos.
4. **Bootstrap:** el contrato v2 exige recuperación del corpus antes de autorizar escritura; hoy no existe corpus. Diseñar y someter a revisión un harness exclusivamente sintético, con entorno y raíz de confianza separados y sin capacidad de activar producción. No deshabilitar triggers, alterar el contrato para aceptar evidencia ficticia ni firmar una aprobación operacional falsa. Mantener CLOSED en el entorno operativo.
5. **Pruebas integrales:** generar corpus 1 KiB, 100 KiB, 1 MiB, 10 MiB, varias versiones KEK y subconjunto reenvuelto; verificar autorización, posesión, auditoría, idempotencia, concurrencia, fallos, BLOB/nonce invariantes en rewrap y hashes. Rotación solo en laboratorio aprobado. Mantener material histórico requerido.
6. **Continuidad:** preparar ARCHIVELOG o estrategia RMAN consistente aprobada; nuevo respaldo coordinado del Oracle que contiene el corpus Transit y del KMS correspondiente; registrar DBID/SCN/redo, hashes, canarios por versión y dependencias. Restaurar en destinos nuevos; usar `scripts/verify-crypto-recovery.ps1` sobre CSV esperado/recuperado. Medir RPO/RTO reales. Probar segunda copia y fallos de custodia; acreditar independencia/inmutabilidad física antes de aprobación.
7. **Observatorio:** actualizar exclusivamente resultados soportados por artefactos cotejados, incluir límites y evidencias de fallo; conservar estados originales. Mantener NO APTO hasta aceptación humana y todos los gates.

## 11. Recolección y verificación local de evidencia

El archivo JSON adjunto a este informe es un inventario derivado, no el JSON original de respaldo ni un manifiesto de activación. Usar los paths y huellas como referencias esperadas. Ejemplo de comprobación de solo lectura desde PowerShell 7.4+ (ubicar el JSON descargado en `evidence/crypto/`):

```powershell
$inventory = Get-Content '.\evidence\crypto\PROGRESO-OPERACIONAL-2026-12-15.json' -Raw | ConvertFrom-Json
$results = foreach ($item in $inventory.artifacts) {
    $actual = $null
    if (Test-Path -LiteralPath $item.path -PathType Leaf) {
        $actual = (Get-FileHash -LiteralPath $item.path -Algorithm SHA256).Hash.ToLowerInvariant()
    }
    [pscustomobject]@{
        id = $item.id; path = $item.path; expected = $item.sha256; actual = $actual
        result = if ($null -eq $actual) {'MISSING'} elseif ($actual -eq $item.sha256) {'MATCH'} else {'MISMATCH'}
    }
}
$results | Format-Table id,result -AutoSize
```

No calcular hashes de secretos en claro ni publicarlos. Para los inventarios CSV de RMAN verificar las ocho piezas con su tamaño/hash esperado, en las dos copias. Guardar nuevas comprobaciones como archivos independientes con hora UTC. Un MATCH solo acredita coincidencia de bytes, no autenticidad de la fuente, recuperación ni independencia.

## 12. Trazabilidad de fuentes de la sesión

Los siguientes nombres identifican transcripciones aportadas al chat; no se presupone que estén en el repositorio. No importar automáticamente los textos brutos (pueden contener material sensible). Revisar localmente y extraer únicamente evidencias sanitizadas.

| Transcripción (Texto pegado(...).txt) | Evidencia |
|---|---|
| 20261215-012411 / 012946 | RMAN base y final, checkpoint, archive logs |
| 20261215-013717 | Hash por pieza, candidato Oracle, SCN y referencia de evidencia |
| 20261215-014355 / 014715 | Huellas del canario y preparación de DR OpenBao |
| 20261215-021735 | Incidencia de auditoría restaurada, original activo |
| 20261215-023106 | Startup NOMOUNT, controlfile, mount y catalogación RMAN |
| 20261215-023905 | Código legacy/Transit, Flyway V1–V6 |
| 20261215-024224 | DDL, runbook, hardening histórico, controlador |
| 20261215-024437 | Contrato v2, continuidad, matriz y recursos |
| 20261215-031212 | Alert log, ORA-00600, apertura RESETLOGS y ABORT |
| 20261215-031836 | Cadena de scripts de arranque |
| 20261215-032447 | Grants, triggers e inventario de archivos del repositorio |
| 20261215-032600 | Autenticación NONE, cuotas, aprovisionamiento y auditoría |
| Salidas de consola directas intercaladas | GEN-003, restauración/canario, RMAN posterior al catálogo, TAR, arranque CRYPT19 y comprobaciones de estado |

## 13. Decisión de cierre y restricciones

**No se autoriza activación operacional.** Preservar originales, volúmenes, copias y evidencias; no ejecutar prune, no recrear CRYPT19, no realizar force-restore sobre origen, no emitir aprobaciones falsas, no usar credenciales root en runtime y no introducir fallback silencioso. Mantener datos exclusivamente sintéticos. Los custodios, DBA y autoridad de aprobación deben acreditar sus responsabilidades de manera independiente. Pendientes específicos: rearranque Oracle DR, revocación/conciliación de credenciales privilegiadas, persistencia del laboratorio, protección e independencia de respaldos, autenticación y segregación efectiva, corpus y pruebas CR-E01/02 y CR-DR01 completas. El propósito es seguridad demostrable, medible y mantenible, no optimización de volumen ni trabajo de Maven fuera del foco.
