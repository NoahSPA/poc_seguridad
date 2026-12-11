# UNIJUD en Docker Desktop

Requiere Docker Desktop con el motor Linux activo en el contexto local `desktop-linux`, Docker Compose, PowerShell 7.4 o superior y una imagen Oracle 19c autorizada. Desde la raíz del proyecto:

```powershell
$env:ORACLE_19C_IMAGE = 'container-registry.oracle.com/database/enterprise:19.3.0.0'
.\docker\scripts\start.ps1
```

El primer arranque genera claves sintéticas en `.poc/docker-secrets/{bd,sistema,crypto}/`, compila Angular, ejecuta pruebas Maven y levanta Oracle más la PoC. Abre [la consulta local](https://127.0.0.1:8443/). Para otro puerto local, define `$env:UNIJUD_PORT` antes de arrancar.

| Cuenta | Archivo en `.poc/docker-secrets/sistema/` | Uso |
| --- | --- | --- |
| `consulta-demo` | `POC_LOGIN_PASSWORD` | Consulta pública, por ejemplo `C-100-2026`. |
| `lector-civil` | `POC_RESERVED_CIVIL_PASSWORD` | Consulta y contenido de prueba de `C-310-2026`. |
| `lector-laboral` | `POC_RESERVED_LABOR_PASSWORD` | Consulta y contenido de prueba de `O-410-2026`. |
| `auditor-demo` | `POC_AUDITOR_PASSWORD` | Pesquisa en `/api/v1/auditoria/eventos` tras iniciar sesión. |
| `admin-demo` | `POC_ADMIN_PASSWORD` | Otorgamiento de permisos excepcionales de simulación. |
| `soporte-demo` | `POC_SOPORTE_PASSWORD` | Simulación y acceso excepcional acotado por permiso. |

### Secretos: carpetas separadas

- **`bd/`** — solo Oracle (`ORACLE_*`, `POC_AUDIT_DB_*`).
- **`sistema/`** — solo login HTTP de la PoC.
- **`crypto/`** — `POC_KEK_V1` (no es contraseña de BD ni de UI).

Detalle: [secrets-inventory.md](docs/secrets-inventory.md). Estado local: `.\docker\scripts\list-secrets.ps1`.

### Contraseñas de base de datos (Oracle)

**No están en Git.** Consulta solo el archivo que necesites:

| Archivo | Usuario / alcance | Para qué sirve |
| --- | --- | --- |
| `ORACLE_PASSWORD` | `SYS` / `SYSTEM` / `PDBADMIN` | Administración del contenedor Oracle (`sqlplus sys/... as sysdba`), listener `UNIJUDPDB`. |
| `ORACLE_JUDICIAL_PASSWORD` | `UNIJUD_APP` | **Datos judiciales**: lo usa Spring Boot (`SPRING_DATASOURCE_PASSWORD`) y Flyway. |
| `POC_AUDIT_DB_OWNER_PASSWORD` | `AUDIT_OWNER` | Creación del esquema de bitácora (`audit-init --provision-audit`). |
| `POC_AUDIT_DB_WRITER_PASSWORD` | `AUDIT_WRITER` | Escritura de eventos y delegaciones. |
| `POC_AUDIT_DB_READER_PASSWORD` | `AUDIT_READER` | Solo lectura de bitácora (pesquisa). |
| `POC_KEK_V1` | en `crypto/` | Clave de cifrado de sobres. |

Ejemplo desde la raíz del repo:

```powershell
Get-Content .poc/docker-secrets/bd/ORACLE_JUDICIAL_PASSWORD
Get-Content .poc/docker-secrets/bd/ORACLE_PASSWORD
Get-Content .poc/docker-secrets/sistema/POC_LOGIN_PASSWORD
```

Cadena JDBC típica para cliente local: `jdbc:oracle:thin:@//127.0.0.1:1521/UNIJUDPDB`.

Si ya existe el volumen `unijud-poc_oracle_data` y falta un archivo, **no inventes** una clave nueva: recupera la copia original de `.poc/docker-secrets` o destruye el volumen sabiendo que pierdes los datos.

Los archivos contienen claves sintéticas en texto plano y están excluidos de Git y del contexto de build. No mezcles carpetas: una clave de `sistema/` nunca se usa como `SPRING_DATASOURCE_PASSWORD`. El inicializador recibe la clave propietaria de la bitácora. La aplicación recibe las claves de las cuentas de prueba y las credenciales limitadas de lectura y escritura. Compose monta los archivos autorizados en cada servicio y el proceso los carga al iniciar. [Secretos de Compose](https://docs.docker.com/compose/how-tos/use-secrets/)

## Servicios y persistencia

| Servicio | Función |
| --- | --- |
| `oracle` | Oracle 19c (`UNIJUDPDB`) con usuarios PoC creados desde `docker/oracle/setup`. La primera creación puede tardar varios minutos. |
| `audit-init` | Prepara el esquema de bitácora y delegaciones en Oracle (`AUDIT_OWNER`). Termina con código `0`. |
| `app` | Flyway sobre `UNIJUD_APP`, valida la bitácora al iniciar y publica HTTPS solo en `127.0.0.1`. |

El volumen `unijud-poc_oracle_data` conserva el catálogo judicial, documentos cifrados, bitácora y delegaciones. Conserva también `.poc/docker-secrets/` (incluidos `ORACLE_PASSWORD`, `ORACLE_JUDICIAL_PASSWORD` y `POC_KEK_V1`) para reabrir ese volumen con las mismas credenciales. Las sesiones y el certificado TLS se regeneran al arrancar `app`; la KEK activa se toma del secreto `POC_KEK_V1`.

Para probar la descarga protegida, define la clave pública Ed25519 en formato DER SPKI codificada en Base64 antes de iniciar Compose. Usa `POC_POSSESSION_LECTOR_CIVIL`, `POC_POSSESSION_LECTOR_LABORAL`, `POC_POSSESSION_CONSULTA_DEMO` o `POC_POSSESSION_SOPORTE_DEMO` según la identidad. Mantén la clave privada en el cliente que firma el desafío. [Contrato de posesión](../docs/api/INVENTARIO.md)

## Comprobación TLS y operación

El certificado autofirmado dura un día. Si el navegador solicita una excepción, compáralo con el PEM exportado del propio contenedor. Puedes comprobar la conexión sin ajustar la confianza del sistema:

```powershell
$compose = @('--context', 'desktop-linux', 'compose', '--project-name', 'unijud-poc', '-f', 'docker/compose/compose.yaml')
docker @compose ps --all
New-Item -ItemType Directory -Path .poc/tls -Force | Out-Null
docker @compose exec -T app cat /tmp/unijud-tls/localhost.pem |
    Set-Content -Encoding ascii .poc/tls/docker-localhost.pem
curl.exe --cacert .poc/tls/docker-localhost.pem https://127.0.0.1:8443/
```

Para renovar el certificado, ejecuta `docker @compose restart app` y vuelve a exportar el PEM. Para consultar los logs, ejecuta `docker @compose logs app audit-init`. Para detener los servicios conservando la bitácora, ejecuta `docker @compose down`.

## Oracle 19c solo (depuración)

Compose principal (`docker/compose/compose.yaml`) ya incluye Oracle. Para levantar únicamente la base en el proyecto `unijud-oracle`, usa `.\docker\scripts\oracle.ps1` con la misma `ORACLE_19C_IMAGE`. El listener queda en `127.0.0.1:1521`.

Acepta la licencia en el [registro de contenedores de Oracle](https://container-registry.oracle.com) e inicia sesión antes de descargar la imagen.

La primera creación de `UNIJUD` / `UNIJUDPDB` puede tardar bastante. SGA de 1024 MB y PGA de 512 MB se aplican solo en esa creación. El contenedor reserva 2 CPU, 4 GB de memoria y 2 GB de memoria compartida, con los límites de archivos, procesos, pila y memoria bloqueada que indica la [guía de la imagen](https://github.com/oracle/docker-images/blob/main/OracleDatabase/SingleInstance/README.md).

`.\docker\scripts\oracle.ps1` guarda `ORACLE_PASSWORD` en `.poc/docker-secrets/bd/` si el volumen todavía no existe. Esa clave es la de `SYS`, `SYSTEM` y `PDBADMIN`. La imagen la recibe por entorno; no la imprime el script. Si el volumen ya existe y falta el archivo, el script se detiene. Para ver el avance sin volcar la configuración resuelta:

```powershell
$oracle = @('--context', 'desktop-linux', 'compose', '--project-name', 'unijud-oracle', '-f', 'docker/compose/oracle.yaml')
docker @oracle logs -f oracle
```

El mensaje `DATABASE IS READY TO USE` indica que el listener acepta conexiones en `127.0.0.1:1521/UNIJUDPDB`. Para detener el contenedor y conservar los datos, ejecuta `docker @oracle down`. Los scripts de `docker/oracle/setup` se montan en solo lectura y se ejecutan al crear la base.
