# Persistencia Oracle del corte Transit

La API optativa trabaja en la PDB de laboratorio con el esquema propietario CRYPTO_OWNER. La cuenta de la aplicación necesita sus permisos judiciales existentes y los grants de 02-grants.sql. CRYPTO_REWRAP se usa en un proceso de mantenimiento separado. El DBA conserva el alta de la relación entre RIT, UUID documental inmutable y escritor autorizado. La PoC admite un documento con múltiples versiones por RIT. Una reasignación de UUID entre causas invalidaría la frontera de autorización y queda fuera de las facultades runtime. El DBA que controla los datos de política o el host forma parte de la frontera de confianza.

1. En una PDB dedicada llamada CRYPTOPDB, un DBA prepara CRYPTO_OWNER con cuota, UNIJUD_APP y CRYPTO_REWRAP con sus mecanismos de autenticación y sesión. Ejecuta `01-create.sql` con `CURRENT_SCHEMA=CRYPTO_OWNER`, luego `02-grants.sql` y `03-verify.sql`. Aplica `06-activation-fence.sql` y `08-rewrap-metadata.sql` antes de conectar el backend actualizado. Los scripts de creación se aplican una sola vez. El control de Oracle arranca cerrado.
2. En el mismo despliegue sintético provisiona el esquema judicial existente, perfiles de prueba, bitácora Oracle y posesión. Vincula un RIT reservado existente en CRYPTO_OWNER.CRYPTO_CASO con su UUID estable y escritor autorizado. El escritor necesita la política directa vigente de lector en el tribunal de la causa y esa asignación explícita. Los grants temporales de lectura sólo permiten leer.
3. Configura el servicio Transit con la identidad y CA del entorno, el bundle firmado v2 y la clave pública institucional. Habilita la ruta con `unijud.transit.enabled=true`. La autorización de escritura requiere además el control Oracle activo con la aprobación exacta. El registro `WRITE_AUTHORIZED` corresponde a la autorización previa. La fila confirmada conserva el UUID de decisión y la clave de idempotencia para correlacionar la escritura efectiva. Consulta el [contrato de activación](../security/crypto/CONTRATO-ACTIVACION.md) y el [inventario de API](../api/INVENTARIO.md).
4. Para mantenimiento, usa una cuenta de sistema separada y ejecuta `cl.unijud.poc.shareds.cryptography.transit.OracleTransitRewrap` con el classpath del backend y sus dependencias. Admite UUID y versión del documento, o `--batch N` con un límite de 1 a 1000 filas. Cada fila actualizada se confirma en su propia transacción. Si sale con código 1, verifica el control y la revisión antes de reintentar. Las filas ya actualizadas quedan fuera del siguiente lote. La identidad SQL de mantenimiento consulta una vista de metadatos y actualiza la DEK envuelta, su versión y la revisión.
5. La comprobación aislada ejecutó 05-test-transactions.sql y revirtió todos los bytes sintéticos. Quedan pendientes la escritura/lectura E2E y el rewrap contra Transit real después de la ceremonia y la activación. Para el gate de continuidad corresponde ensayar RMAN y Raft en destinos nuevos con custodia independiente.

[DDL manual y pruebas](../../sql/crypto-poc/) · [Evidencia Oracle](../../evidence/crypto/oracle/oracle-sql.json)

Para el CLI configura `BAO_ADDR`, `BAO_CA_FILE`, `BAO_TOKEN_FILE`, `CRYPTO_ORACLE_URL` y `CRYPTO_REWRAP_PASSWORD_FILE`. La aprobación requiere `ACTIVATION_MANIFEST`, `ACTIVATION_PUBLIC_KEY_DER`, `CRYPTO_ENVIRONMENT`, `ACTIVATION_MANAGER_ID`, `ACTIVATION_CLUSTER_ID`, `ACTIVATION_SIGNER_ID`, `ACTIVATION_SEAL_GENERATION`, `ACTIVATION_SNAPSHOT_ID` y `ACTIVATION_SNAPSHOT_SHA256`.

## Arranque optativo

El overlay Docker usa la red externa interna `unijud-crypto-poc_crypto`. Agent y backend se conectan a esa red. Oracle, el inicializador de auditoría, frontend y observatorio mantienen sus redes existentes. El overlay presupone una PDB Oracle sintética ya aprovisionada y accesible desde el backend. `UNIJUD_TRANSIT_ORACLE_URL` identifica la PDB que contiene catálogo, auditoría y el esquema Transit. Las credenciales Oracle del backend siguen el mecanismo de secretos del Compose base.

Prepara las rutas externas `UNIJUD_TRANSIT_CA_FILE`, `UNIJUD_TRANSIT_ROLE_ID_FILE`, `UNIJUD_TRANSIT_INBOX_DIR`, `UNIJUD_TRANSIT_SINK_DIR`, `UNIJUD_TRANSIT_CONFIG_DIR` y `UNIJUD_TRANSIT_APPROVAL_DIR`. Agent usa UID 10002 con grupo 10001 para el sink, que el backend monta en solo lectura. Restringe el inbox al proceso emisor y a Agent según el [contrato de identidad](../security/crypto/CONTRATO-IDENTIDAD.md). La CA se monta como archivo público individual. El directorio de aprobación se monta completo para que el renombre atómico llegue al backend.

En el directorio de configuración prepara `application-transit.properties` con las propiedades del contrato y las rutas del contenedor:

```properties
unijud.transit.enabled=true
unijud.transit.origin=https://openbao:8200
unijud.transit.ca=/run/unijud-transit/ca.pem
unijud.transit.token=/run/unijud-transit/sink/token
unijud.transit.manifest=/run/unijud-transit/approval/activation.json
unijud.transit.public-key=/run/unijud-transit/approval/signer.der
```

Añade entorno, gestor, clúster, firmante, generación y snapshot del inventario autorizado. Solo habilita la aprobación al superar recuperación. Desde la raíz, con Oracle, auditoría e imagen backend ya preparados:

```powershell
docker compose -f infra/crypto-poc/agent.compose.yaml up -d
docker compose -f docker/compose/compose.yaml -f docker/compose/transit.yaml up -d --no-deps app
```

En Local importa un archivo equivalente con `SPRING_CONFIG_IMPORT` y rutas de Windows o Linux. Configura la URL HTTPS del DNS incluido en el certificado y la CA correspondiente. El cliente Java impone verificación de hostname y cadena. La ruta privada y los permisos del directorio de token se preparan antes de iniciar. Los overlays fueron validados con `docker compose config`. La conexión con la PDB y el gestor originales queda pendiente del gate.

## Diagnóstico local sin secretos

El JDK registra `cl.unijud.OpenBaoRequest` y `cl.unijud.TransitOperation` cuando JFR está habilitado. Un operador con acceso autorizado al proceso puede capturar una ventana acotada con `jcmd <pid> JFR.start name=transit settings=default duration=60s filename=<ruta-protegida>` y filtrar por esos eventos con `jfr print --events cl.unijud.OpenBaoRequest,cl.unijud.TransitOperation <grabacion>`. Los campos propios incluyen clase de operación, resultado agregado, duración, backoff y versión aprobada cuando corresponde. El observatorio publica resultados sanitizados y madurez. Conservar las grabaciones brutas en la estación de operación y publicar solo agregados. La vigencia del emisor, el respaldo verificado y la restauración se evidencian en sus procesos operativos.

Desde la raíz, exporta una captura autorizada con `node observatory/scripts/export-transit-metrics.mjs <grabacion> <informe-nuevo.json>`. Si `jfr` no está en PATH, indica su ejecutable en `UNIJUD_JFR_BIN`. El resultado contiene ventana observada, salud, backoff, versiones y conteos y latencias p50/p95 por operación. Tras revisar el resumen, cópialo como `crypto/transit-metrics.json` dentro de la ruta de evidencia del Observatorio y reconstruye su instantánea. Si no hubo muestras de un indicador, la vista lo indica.
