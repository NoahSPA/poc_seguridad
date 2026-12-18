# ADR-019: esquema Oracle de respaldo para migración de identificadores

- Estado: ACEPTADA PARA LA PoC
- Fecha: 2026-12-18
- Alcance: entorno Oracle aislado de la PoC

## Decisión

Se crea el esquema `UNIJUD_BACKUP` como clon lógico de `UNIJUD_APP` mediante
Oracle Data Pump. El esquema usa una credencial dedicada almacenada en
`.poc/docker-secrets/bd/UNIJUD_BACKUP_PASSWORD`, tiene únicamente `CREATE
SESSION` y no forma parte del runtime de la aplicación.

El esquema `UNIJUD_APP` permanece como runtime activo y no se modifica durante
la creación ni la validación del respaldo. La migración de identificadores
`RAW(16)` a `VARCHAR2(36)` se ensayará primero sobre `UNIJUD_BACKUP`.

## Evidencia

- [UNIJUD-BACKUP-2026-12-18](../../evidence/database/UNIJUD-BACKUP-2026-12-18.md)
- Export e import Data Pump completados sin errores.
- El clon contiene 47 tablas y fue validado con conexión directa como
  `UNIJUD_BACKUP`.

## Límites

Este respaldo lógico y su clonación no demuestran todavía una restauración
ante desastre ni un rollback de la migración. Esas pruebas quedan pendientes
y deben ejecutarse antes de modificar `UNIJUD_APP`.
