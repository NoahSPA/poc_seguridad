# ADR-018 — Runtime Oracle y auditoría del modelo centralizado

Estado: ACEPTADA PARA LA PoC  
Fecha: 2026-12-18

## Contexto

El repositorio conserva documentos históricos que describen H2 y las cuentas `AUDIT_OWNER`, `AUDIT_WRITER` y `AUDIT_READER`. El runtime vigente de la PoC, sin embargo, arranca con Oracle 19c aislado, conecta la aplicación como `UNIJUD_APP` y la auditoría central se persiste en `UNIJUD_APP.auditoria_seguridad`.

## Decisión

Para el corte actual, Oracle es el único runtime de persistencia. El modelo activo de aplicación, autorización, documentos y auditoría es `UNIJUD_APP`; no se usa H2 ni un fallback de `perfil_auditor` para resolver o escribir auditoría. Un fallo de lectura o escritura de la bitácora cierra la operación y no libera contenido.

La separación física de cuentas de aplicación, auditoría, lectura y mantenimiento, junto con privilegios Oracle mínimos, retención, restauración y backup institucionales, queda como requisito de una futura implementación productiva. No se declarará implementada en la PoC mientras no exista evidencia Oracle de solo lectura de privilegios y de recuperación.

## Consecuencias

- Las pruebas de persistencia deben ejecutarse contra Oracle aislado y datos sintéticos.
- Las referencias a H2 o `AUDIT_*` en evidencias históricas se conservan como historial, pero no representan el estado actual.
- El Observatorio debe mostrar la deuda de segregación, retención, backup/restauración y límite frente a DBA.
- El modelo no se considera cerrado hasta validar DDL, snapshot desplegado, restricciones, rollback de auditoría y lectura directa de ciphertext.

## Verificación requerida

`pwsh scripts/data-governance.ps1 validate` debe terminar sin fallos; después debe producirse un `deployed-snapshot.json` de solo lectura autorizado, seguido de `verify`. La suite Maven debe ejecutarse con el toolchain fijado y sus errores deben quedar resueltos o registrados como bloqueos reproducibles.
