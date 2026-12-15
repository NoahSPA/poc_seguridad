# OpenBao Transit en la PoC Oracle

## Preparación histórica anterior a la ceremonia

Desde la raíz del proyecto, PowerShell 7.4+ y Docker Compose levantan un nodo en una red interna, sin puertos publicados. En Windows se usa Docker Desktop Linux. La clave privada del servidor se genera en el directorio local excluido de Git. El propietario del host debe restringir su ACL. El certificado solo contiene el nombre DNS interno `openbao`. En Linux el operador debe dar acceso de lectura a los tres archivos al UID 100 antes de iniciar el servicio, manteniendo la clave privada restringida. La CA privada efímera se descarta después de emitir el certificado de 30 días. En un entorno compartido se requiere una PKI administrada.

El script TLS valida y reutiliza una identidad existente. Si los archivos están incompletos, caducados o no corresponden entre sí, conserva los archivos para revisar la recuperación y la renovación de la identidad.

Los siguientes comandos documentan el arranque inicial. Para el clúster existente, consultar estado sin recrear el contenedor ni ejecutar preflight.

```powershell
./infra/crypto-poc/scripts/new-tls.ps1
docker compose -f infra/crypto-poc/compose.yaml up -d --wait
./infra/crypto-poc/scripts/preflight.ps1 -Report <informe-nuevo.json>
```

El preflight recrea solo el contenedor de laboratorio anterior a la ceremonia. Compara el nombre del volumen y el inode de la base antes y después y prueba DNS y CA. El servicio responde a salud aun sellado. La disponibilidad de Transit requiere inicialización, desellado y autorización por separado. OpenBao 2.7.3 retiró mlock. La imagen corre como UID 100 sin capabilities y el límite de swap del cgroup se verifica en cero. El volumen de auditoría es independiente del de Raft. La imagen OpenBao está bajo MPL-2.0. [Release oficial](https://github.com/openbao/openbao/releases/tag/v2.7.3) · [Licencia de la versión](https://github.com/openbao/openbao/blob/v2.7.3/LICENSE) · [E23 y recreación](../../evidence/crypto/openbao/preflight.json)

## Estado de la instancia y preparación de clústeres nuevos

La instancia PoC existente ya está inicializada y desellada. El registro de custodia indica GEN-003 y un snapshot preliminar. La asociación Oracle, la independencia de las copias y la restauración siguen pendientes de verificación. Las instrucciones de inicialización de esta sección corresponden exclusivamente a clústeres nuevos y autorizados. El arranque del vertical existente usa la [guía rápida](../../docs/operations/GUIA-RAPIDA.md) y el [contrato de activación](../../docs/security/crypto/CONTRATO-ACTIVACION.md).

Requiere un operador de seguridad autorizado, cinco custodios con claves públicas individuales verificadas y dos destinos de respaldo independientes e inmutables disponibles. La aplicación debe mantener suspendidas las escrituras protegidas y el rewrap hasta la activación de la versión. Realizar en una estación de administración aislada con TLS y con el CLI 2.7.3. Las políticas de este directorio se aplican por una identidad administrativa temporal. Conservar solo evidencia sin secretos.

1. Verificar la identidad del nodo y el estado inicial. Los custodios generan cinco claves PGP independientes. Verificar sus huellas por un segundo canal. Inicializar con `bao operator init -key-shares=5 -key-threshold=3 -pgp-keys=<cinco-claves-publicas> -root-token-pgp-key=<clave-publica-del-operador>` en sesión privada con salida directa a un medio protegido. Distribuir cada sobre cifrado a su custodio. Desellar interactivamente con tres custodios separados. Registrar generación de sellado y responsables.
2. Habilitar inmediatamente auditoría con `bao audit enable file file_path=/openbao/logs/audit.json log_raw=false`. Mantener controles de acceso al volumen y revisar su disponibilidad. Montar `bao secrets enable -path=transit transit` y `bao auth enable approle`. Crear la KEK con `bao write transit/keys/unijud-reservados type=aes256-gcm96 exportable=false allow_plaintext_backup=false`. Verificar `deletion_allowed=false`, exportación y backup en claro deshabilitados y rotación automática desactivada.
3. Instalar y asociar las ACL aprobadas mediante una identidad administrativa delegada. El AppRole usa `unijud-app` y la política separada de renovación cuando supere la prueba efectiva. Mantener la política default excluida, SecretID obligatorio de un solo uso, token service de 5 minutos y máximo de 15 minutos. El emisor delegado entrega SecretID mediante response wrapping. El Agent entrega a Java únicamente el token de aplicación mediante archivo protegido y se ocupa de renovación y reautenticación. Verificar la administración delegada antes de considerar cualquier revocación root. [Contrato de identidad](../../docs/security/crypto/CONTRATO-IDENTIDAD.md) · [Matriz ACL](../../docs/security/crypto/MATRIZ-ACL.md)
4. Generar canario sintético institucional por versión en sesión protegida y conservar solo su identificador, DEK envuelta y hash del fixture en la custodia autorizada. Mantener la versión en preparación hasta que dos copias independientes se hayan verificado y se descifre el canario en un destino limpio. Un manifiesto de activación debe estar firmado por la autoridad independiente. El servicio recibe únicamente la clave pública verificadora. Aplicar el contrato de `SignedActivation` del backend, incluida la referencia al acta real de restauración.
5. Verificar en vivo con las identidades de aplicación, rewrap, rotación y backup. Aplicación puede generar DEK, leer metadatos y desenvolver solo el alias aprobado. Rewrap solo llama a transit/rewrap. Rotación lee metadatos y rota. Backup solo lee snapshot. Validar denegaciones sin intentar destruir ni exportar una clave real. Registrar resultado, política y hora, con respuestas redactadas.

## Backup, rotación y respuesta a compromiso

El DBA proporciona backup RMAN íntegro, SCN objetivo y archivelogs, identidad del conjunto y referencia a su evidencia de lectura desde el dominio de recuperación. El emisor entrega al operador un token service de respaldo de vida corta, sin política default, con `unijud-backup` y permiso separado de auto-revocación. Guardarlo en un archivo privado en almacenamiento temporal y eliminar el archivo tras el intento. El script intenta revocar el token al concluir la operación de snapshot, incluso si falla el respaldo. Si no puede hacerlo, el operador verifica la revocación o expiración con el emisor usando el accessor. El identificador del clúster se coteja con el estado autenticado por TLS antes de usar la credencial. Los custodios suministran la generación vigente y el inventario de versiones necesario para el SCN.

```powershell
./infra/crypto-poc/scripts/save-snapshot.ps1 -Mode Docker -Origin https://openbao:8200 `
  -CaFile $caPublica -TokenFile $credencialPrivada -ClusterId $clusterConfirmado `
  -PrimaryDirectory $almacenA -SecondaryDirectory $almacenB -SealGeneration $generacion `
  -KekVersions $versionesInventariadas -OracleBackupId $backupRman -OracleScn $scn `
  -OracleEvidenceId $evidenciaRman
```

El modo Docker usa la imagen fijada por digest si ya está disponible localmente, en la red interna, sin volúmenes Raft. El directorio primario debe admitir escritura por el ejecutor limitado UID 100. El modo `-Mode Local` usa el binario `bao` 2.7.3 verificado y un origen HTTPS que resuelva desde la estación y coincida con el SAN del certificado. El destino debe estar fuera del repositorio, con control de permisos y retención. Las referencias Oracle son opcionales como grupo para un snapshot preliminar. El inventario comprueba el SHA-256 de cada copia final y registra como máximo un candidato coordinado, con independencia, restauración y activación pendientes. Dos directorios sobre el mismo disco solo representan dos copias del archivo.

Verificar por separado la existencia, independencia e inmutabilidad, junto con el respaldo real Oracle y los canarios. Alertar ante copia parcial, hash incorrecto, antigüedad excesiva o falta de versión. Una extensión `.partial` o un archivo final sin inventario indica una operación que requiere revisión. El estado de respaldo restaurado y el estado de activación se autorizan mediante evidencia y firma externas a este script. Programar y monitorear según el RPO acordado.

En OpenBao 2.7.3 datakey admite key_version explícita. El cliente debe especificarla y contrastar el prefijo devuelto con el registro activo. La aplicación puede leer metadatos y el rol rewrap solo envía la DEK envuelta y la versión destino. [Fuente del handler versionado](https://github.com/openbao/openbao/blob/v2.7.3/internal/builtin/logical/transit/path_datakey.go)

Durante rotación, retirar escritores y trabajos de rewrap, drenar transacciones abiertas, rotar con la identidad de mantenimiento y conservar las claves históricas. Confirmar respaldo, recuperación de canarios y manifiesto firmado antes de reabrir escrituras. Registrar avance y CAS de rewrap por registro, comparar IV/ciphertext y probar reinicio del lote. Ante compromiso, cerrar acceso al dominio afectado, revocar identidades, aislar proceso e inventariar documentos y copias. Preservar auditoría. Evaluar recifrado con DEK nuevas y una KEK nueva recuperable, además del reemplazo de credenciales. Mantener accesibles los históricos necesarios bajo custodia.

## Recuperación pendiente

El responsable DR y el DBA crean un destino nuevo sin acceso a volúmenes fuente y sin tráfico de negocio. Seleccionan conjuntos compatibles para el SCN de Oracle y las versiones de KEK, verifican hashes/retención y prueban la copia secundaria si la primaria está dañada. Restauran Oracle con RMAN y archivelogs en ese destino. La identidad de restauración de OpenBao usa solo el endpoint estándar de snapshot. Con claves de sellado compatibles se emplea `bao operator raft snapshot restore <archivo>`. Un clúster nuevo con generación de sellado distinta puede necesitar restauración forzada. Ese paso exige revisión y doble autorización humanas bajo el procedimiento de emergencia, verificación del destino y disponibilidad previa del quórum histórico. Nunca ejecutarlo sobre la instancia original.

Desellar el destino con la generación apropiada, reconciliar políticas, AppRoles y tokens restaurados y revocar credenciales obsoletas antes de habilitar tránsito. Probar todos los canarios históricos y el corpus sintético por hash con autorización real. Detener apertura si falta cualquier KEK, solo hay dos custodios o falla la auditoría. Registrar SCN alcanzado, RPO, RTO y copia utilizada. Enviar al firmante únicamente evidencia sanitizada. Para el respaldo preliminar de la instancia existente aún deben verificarse las copias independientes y la restauración conjunta. [CLI Raft](https://openbao.org/docs/commands/operator/raft/) · [Inicialización](https://openbao.org/docs/commands/operator/init/)
