# Respaldo Oracle `UNIJUD_BACKUP`

- Fecha UTC: 2026-12-18
- Entorno: Docker, Oracle aislado de la PoC, servicio `UNIJUDPDB`
- Origen: `UNIJUD_APP`
- Destino: `UNIJUD_BACKUP`
- Credencial: `.poc/docker-secrets/bd/UNIJUD_BACKUP_PASSWORD` (no se registra su valor)
- Propósito: resguardar el corte antes de ensayar la migración de identificadores
  `RAW(16)` a `VARCHAR2(36)`.

## Ejecución

Se ejecutó Oracle Data Pump con un directorio dedicado `UNIJUD_BACKUP_DIR`:

```text
expdp UNIJUD_APP/<secret>@//localhost:1521/UNIJUDPDB \
  DIRECTORY=UNIJUD_BACKUP_DIR \
  DUMPFILE=unijud_app_backup_20261218.dmp \
  LOGFILE=unijud_app_backup_20261218_exp.log \
  SCHEMAS=UNIJUD_APP CONTENT=ALL

impdp system/<secret>@//localhost:1521/UNIJUDPDB \
  DIRECTORY=UNIJUD_BACKUP_DIR \
  DUMPFILE=unijud_app_backup_20261218.dmp \
  LOGFILE=unijud_app_backup_20261218_imp.log \
  REMAP_SCHEMA=UNIJUD_APP:UNIJUD_BACKUP \
  TABLE_EXISTS_ACTION=REPLACE
```

Resultado: exportación completada a las 02:17:33 UTC e importación completada
a las 02:17:52 UTC, sin errores reportados por Data Pump.

## Verificación directa del esquema clonado

La conexión directa autenticó como `UNIJUD_BACKUP` en `unijudpdb` y devolvió:

| Tabla | Filas |
|---|---:|
| `CAUSA` | 68 |
| `CAUSA_VERSION` | 107 |
| `USUARIO` | 26 |
| `AUDITORIA_SEGURIDAD` | 61 |
| `DOCUMENTO` | 16 |
| `DOCUMENTO_VERSION` | 25 |

El inventario importado contiene 47 tablas. `UNIJUD_APP` no fue alterado.

## Estado y límites

Estado: **VERIFICADO como respaldo lógico y clon de trabajo**.

Pendiente: restauración destructiva controlada, prueba de recuperación,
rollback de la migración UUID y validación completa de constraints, índices y
triggers después de la migración. No se declara todavía capacidad de
recuperación ante desastre.
