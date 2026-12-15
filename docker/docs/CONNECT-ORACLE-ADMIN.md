# Conectar como SYS (admin contenedor)

## Verificación en tu máquina

Desde `docker/scripts` (evita el bloqueo de política de ejecución):

```text
test-oracle-sys.cmd
```

O con PowerShell explícito, desde la raíz del repositorio:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\docker\scripts\test-oracle-sys.ps1
```

Si reporta `SYS autenticado: OK`, la clave en `.poc/docker-secrets/bd/ORACLE_PASSWORD` corresponde al contenedor indicado. El arranque completo usa `unijud-oracle`. La base suelta de depuración usa `poc-oracle19c`. Pasa ese nombre con `-ContainerName` si no es el predeterminado del script. El fallo suele estar en el cliente (rol, service name o puerto).

## SQL Developer (recomendado)

| Campo | Valor |
| --- | --- |
| Tipo de conexión | Básica |
| Nombre de usuario | `sys` |
| Contraseña | contenido de `.poc\docker-secrets\bd\ORACLE_PASSWORD` (una línea, 24 caracteres hex; sin espacios) |
| **Rol** | **SYSDBA** (obligatorio para SYS) |
| Host | `127.0.0.1` |
| Puerto | `1521` |
| Tipo | **Nombre del servicio** (no SID) |
| Nombre del servicio | `unijudpdb` |

Alternativa para operaciones a nivel CDB: nombre del servicio `UNIJUD`, mismo rol **SYSDBA**.

No uses `localhost` si tu cliente resuelve a IPv6 y falla; prueba `127.0.0.1`.

## Cadena sqlplus (desde el contenedor)

```powershell
Get-Content .poc\docker-secrets\bd\ORACLE_PASSWORD -Raw | ForEach-Object {
  docker exec -i poc-oracle19c sqlplus -s "sys/$($_.Trim())@localhost:1521/unijudpdb as sysdba"
}
```

Luego `SELECT instance_name, status FROM v$instance;`

## Errores frecuentes

| Síntoma | Causa |
| --- | --- |
| ORA-01017 | Contraseña mal copiada, o **falta rol SYSDBA** |
| ORA-12514 / listener | Service name incorrecto; usa `unijudpdb` o `UNIJUD`, no `XE` |
| ORA-12541 | Contenedor parado o puerto distinto de `1521` |
| Usuario `SYSTEM` | No es lo mismo que `SYS`; la PoC documenta `ORACLE_PASSWORD` para **SYS** |

## Usuarios de aplicación (no SYS)

| Uso | Usuario | Archivo | Rol en cliente |
| --- | --- | --- | --- |
| Datos judiciales | `UNIJUD_APP` | `bd/ORACLE_JUDICIAL_PASSWORD` | Normal (sin SYSDBA) |
| Bitácora | `AUDIT_OWNER` / `AUDIT_WRITER` / `AUDIT_READER` | `bd/POC_AUDIT_DB_*` | Normal |

Service name: `unijudpdb` en todos los casos.

## ¿Se migraron los datos?

No hubo **export/import** desde H2. En Oracle:

1. **Esquema judicial** — Flyway (`db/migration-oracle`) al **arrancar Spring** con `UNIJUD_APP`.
2. **Filas sintéticas** — scripts Flyway V1–V5 (casos, perfiles).
3. **`documento_reservado`** — se llena al arrancar la app con `POC_CRYPTO_SEED_FIXTURES=true` (Docker Compose ya lo activa).
4. **Bitácora** — tablas en `AUDIT_OWNER` (vacías hasta usar la API).

Si aún no levantaste `app` contra Oracle, `UNIJUD_APP` puede no tener tablas.

Consultas de verificación (SQL Developer, usuario `UNIJUD_APP`, sin SYSDBA):

- `docker/sql/verificar-datos-oracle.sql`
- `docker/sql/verificar-bitacora-oracle.sql` (como `AUDIT_OWNER` o `AUDIT_READER`)