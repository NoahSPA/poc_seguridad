# Evidencia del hardening Java, OpenBao y Oracle

Ejecución del 14 de diciembre de 2026 en America/Santiago. Las horas de esta evidencia están en UTC del 15 de diciembre. Base Git `43c74b8dfd9f0c81fc44c44616fecc92356517bc` con cambios locales. El inventario SHA-256 identifica el estado evaluado.

## Backend Java

Windows x64, Temurin 25.0.5.1+2, Maven 3.9.16, Spring Boot 4.0.10 y Surefire 3.5.6. Comando ejecutado con acceso a loopback para los servidores locales de prueba y Maven offline.

```powershell
mvn -o -B -ntp -s <settings-cache> "-Dmaven.repo.local=<repo>/.tools/cache/maven" -f backend/pom.xml clean verify
```

El perfil temporal de Maven añadió el repositorio Central y el repositorio de plugins con el ID `central-8fac3ebd6edbaca3c794783fa38088af0aa128e7` para resolver las coordenadas de la caché local. Maven terminó a las **00:22:07 UTC**, salida **0**, 127 pruebas, 126 aprobadas, 0 fallos, 0 errores, 1 omitida. La prueba optativa `measuresPublicAndDelegatedContentOverHttps` requiere `UNIJUD_B08_RESULTS`. El primer intento con restricciones de red obtuvo 58 errores de contexto por `Permission denied: connect`. Se repitió con loopback autorizado.

| Identificador | Suite | Aprobadas |
|---|---|---:|
| CR-J01/04 | OpenBaoTransitContractTest, OpenBaoTransitTransportTest, TransitEnvelopeTest | 13 |
| CR-J02 | SignedActivationTest | 28 |
| CR-J03 | OracleActivationFenceTest | 3 |
| CR-J04 | TransitOperationEventTest | 1 |

Reportes locales `backend/target/surefire-reports/TEST-*.xml`. SHA-256 del JAR `bdc17ca7b4f475b2fe3168b4191b9efefa702f40feecc948684bd41c1fd2848a`.

## OpenBao real

CR-B01 ejecutó `test-transit-contract.ps1` y `test-transit-java.ps1` contra OpenBao 2.7.3 desechable, imagen fijada por digest, TLS con CA verificada, sin puertos publicados. Se comprobó que una petición explícita de v1 devuelve wrapper v1 y el entero `key_version=1` cuando el gestor tiene v2. Java verificó metadatos, generación, unwrap y rewrap a v2. Las identidades restringidas probaron denegaciones efectivas. La instancia original solo se consultó con `bao status -format=json`. A las **00:34:39 UTC** informó inicializada, desellada, Raft y Shamir 3/5. [Contrato real y huellas](openbao/TRANSIT-JAVA-CONTRATO.md)

CR-B02 verificó siete etapas con OpenBao y Agent reales, usando TTL de laboratorio, incluida la renovación y reautenticación en el mismo proceso. La prueba Spring Boot de sustitución de archivo por solicitud se ejecutó con un servidor TLS de prueba. El ensayo de respaldo inicialmente ejecutó cuatro escenarios con CLI simulado y ACL de Windows reales. [Identidad y respaldo](openbao/identity-and-snapshot-hardening.json)

CR-B03 verificó un snapshot Raft preliminar real de **32 281 bytes** con `save-snapshot.ps1` en modo Docker, TLS validado y token limitado. SHA-256 `ad4e53ccf4c829b27221b62cd21389368acffeeefad3758a646073cf00001bbc`. El inventario registró una copia, salida 0 y auto-revocación exitosa por CLI. Queda pendiente probar un segundo acceso tras revocar. Las cinco identidades de aplicación, rewrap, rotación, respaldo y restauración pasaron su matriz de capacidades consultada en el clúster de laboratorio. El snapshot histórico del clúster original sigue pendiente de cotejo. [Evidencia CR-B03, 00:45:26 UTC](openbao/raft-backup-contract.json)

## Oracle 19c real

Oracle Database Enterprise 19.3 en Docker Linux, contenedor de pruebas `unijud-crypto-oracle-20261213`, red `none`, sin puertos, SID CRYPT19 y PDB CRYPTOPDB. Se aplicaron el pin y la vista usando SQL*Plus local en el contenedor. Se repitió el ensayo con el trigger final a las **00:20:46 UTC**, salida **0**.

| ID | Resultado |
|---|---|
| CR-O01 | PASS. DDL aditivo válido. Escritura rechazada con ORA-20038, reactivación sin nueva secuencia y eliminación rechazadas con ORA-20039, rollback sin filas persistidas. La cuenta de rewrap conserva tres columnas de actualización en la vista y pierde acceso directo a la tabla. |
| CR-O02 | PASS. Dos sesiones. Una retiene la fila cerrada y la otra recibe ORA-30006 del trigger y revierte. |

Reproducción en una PDB de pruebas ya aprovisionada. Ejecutar `06-activation-fence.sql` y `08-rewrap-metadata.sql` una sola vez; aplicar los prefijos de sesión a cada script.

```powershell
$prefix = @('WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK',
  'ALTER SESSION SET CONTAINER=CRYPTOPDB;',
  'ALTER SESSION SET CURRENT_SCHEMA=CRYPTO_OWNER;')
@($prefix; Get-Content sql/crypto-poc/07-test-closed-fence.sql) |
  docker exec -i -u oracle -e ORACLE_SID=CRYPT19 unijud-crypto-oracle-20261213 sqlplus -L -S '/ as sysdba'
```

Para CR-O02, mantener en la primera sesión una actualización sin confirmar de `estado='CLOSED'` sobre la fila `id=1`. Ejecutar `09-test-fence-contended.sql` en la segunda antes de confirmar el cierre y revertir la primera al finalizar. La prueba retuvo el bloqueo durante 15 segundos con `DBMS_SESSION.SLEEP`. El contenedor quedó detenido después de la verificación.

## Observatorio y despliegue opcional

A las 00:19:32 UTC `docker compose config --format json` validó `agent.compose.yaml` y el overlay `transit.yaml` con valores sintéticos. Agent y backend son los únicos componentes nuevos conectados a la red externa criptográfica. El Agent se configura sin puertos y con raíz de solo lectura.

A las 00:46:49 UTC volvieron a pasar el validador, cinco pruebas Node 24 y el build del Observatorio con el índice final. El portal mantiene el veredicto NO APTO. A las 00:23:13 UTC se verificó el exportador con JFR real y un evento sintético. La salida agregó la versión y el conteo y excluyó un campo fuera del catálogo. No hay captura operacional publicada.

## Límite de la evidencia

CR-E01/02 y CR-DR01 siguen bloqueadas. El snapshot preliminar y GEN-003 constan como antecedentes aportados, pendientes de cotejo operativo con ambas copias, respaldo Oracle y restauración. No se publicaron aprobaciones ni se habilitaron escrituras protegidas. La revisión de diseño y cambios críticos fue independiente dentro de esta sesión. La aceptación sigue a cargo del equipo.

[68 huellas SHA-256 del estado evaluado](hardening-hashes.json) · [Matriz de pruebas](../../docs/security/crypto/MATRIZ-PRUEBAS.md)
