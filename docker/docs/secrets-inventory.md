# Inventario de secretos PoC

Estructura obligatoria bajo `.poc/docker-secrets/`:

| Carpeta | Contenido | No debe incluir |
| --- | --- | --- |
| **`bd/`** | Oracle: `ORACLE_PASSWORD`, `ORACLE_JUDICIAL_PASSWORD`, `POC_AUDIT_DB_*` | Claves de login HTTP |
| **`sistema/`** | Cuentas demo UI: claves `POC_*_PASSWORD` y secretos TOTP `POC_*_TOTP_SECRET` | Usuarios Oracle |
| **`crypto/`** | `POC_KEK_V1` (cifrado de sobres) | Contraseñas de login ni de BD |

Compose y scripts **solo** leen cada archivo desde su carpeta (`docker/scripts/secrets-layout.ps1`). Un layout antiguo con archivos sueltos en la raíz se migra al arrancar `scripts/start.ps1` o `scripts/list-secrets.ps1`.

## `bd/` — base de datos Oracle

| Archivo | Usuario Oracle |
| --- | --- |
| `ORACLE_PASSWORD` | `SYS` / admin del contenedor |
| `ORACLE_JUDICIAL_PASSWORD` | `UNIJUD_APP` |
| `POC_AUDIT_DB_OWNER_PASSWORD` | `AUDIT_OWNER` |
| `POC_AUDIT_DB_WRITER_PASSWORD` | `AUDIT_WRITER` |
| `POC_AUDIT_DB_READER_PASSWORD` | `AUDIT_READER` |

## `sistema/` — login HTTP (Spring Security)

| Archivo | Usuario en la UI |
| --- | --- |
| `POC_LOGIN_PASSWORD` | `consulta-demo` |
| `POC_RESERVED_CIVIL_PASSWORD` | `lector-civil` |
| `POC_RESERVED_LABOR_PASSWORD` | `lector-laboral` |
| `POC_AUDITOR_PASSWORD` | `auditor-demo` |
| `POC_ADMIN_PASSWORD` | `admin-demo` |
| `POC_SOPORTE_PASSWORD` | `soporte-demo` |
| `POC_LOGIN_TOTP_SECRET` | TOTP de `consulta-demo` |
| `POC_RESERVED_CIVIL_TOTP_SECRET` | TOTP de `lector-civil` |
| `POC_RESERVED_LABOR_TOTP_SECRET` | TOTP de `lector-laboral` |
| `POC_AUDITOR_TOTP_SECRET` | TOTP de `auditor-demo` |
| `POC_ADMIN_TOTP_SECRET` | TOTP de `admin-demo` |
| `POC_SOPORTE_TOTP_SECRET` | TOTP de `soporte-demo` |

## `crypto/`

| Archivo | Uso |
| --- | --- |
| `POC_KEK_V1` | Clave maestra Base64 para envelope encryption |

## Comandos

```powershell
.\docker\scripts\list-secrets.ps1
.\docker\scripts\list-secrets.ps1 -GenerateMissing   # solo sin volumen Oracle
```

TLS (`POC_TLS_PASSWORD`) no se guarda aquí: se genera en memoria en cada arranque del contenedor `app`.