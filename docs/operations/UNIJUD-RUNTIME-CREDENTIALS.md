# Credencial runtime Oracle de la PoC

- Cuenta: `UNIJUD_RUNTIME`
- PDB: `UNIJUDPDB`
- Estado verificado: `OPEN`
- Propietario físico del esquema: `UNIJUD_APP` (sin cambios)
- Contraseña: `.poc/docker-secrets/bd/UNIJUD_RUNTIME_PASSWORD` (fuera de Git; no publicar)
- Privilegios: `CREATE SESSION`, `CREATE SYNONYM` y permisos explícitos `ALL` sobre tablas de `UNIJUD_APP` y `AUDIT_OWNER`; `SELECT` sobre secuencias existentes.
- Verificación: conexión SQL*Plus exitosa como `UNIJUD_RUNTIME`; cuenta `OPEN`; 708 grants de objetos registrados.
- Servicios: Oracle no fue detenido ni reiniciado.

## Límites

Esta cuenta no tiene `DBA`, no reemplaza aún la configuración JDBC de la aplicación y no cambia el propietario del esquema. La KEK `POC_KEK_V1`, OpenBao, TLS y las credenciales de auditoría siguen siendo dependencias independientes.
