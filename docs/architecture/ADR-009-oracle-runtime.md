# ADR-009 — Runtime judicial y bitácora en Oracle 19c

## Estado
Aprobado para el corte Docker de la PoC (2026-12-10).

## Contexto
La PoC usaba H2 en memoria para el catálogo judicial y H2 en archivo para auditoría y delegaciones. El plan prevé Oracle cuando el entorno lo requiere.

## Decisión
- **Docker / despliegue reproducible:** Oracle 19c (`UNIJUDPDB`) con `UNIJUD_APP` (Flyway en `db/migration-oracle`) y esquema `AUDIT_OWNER` con cuentas `AUDIT_WRITER` / `AUDIT_READER`.
- **Pruebas automatizadas:** perfil Spring `h2` y migraciones `db/migration` sin Oracle en CI local.
- **Arranque local sin Docker:** sigue disponible con `SPRING_PROFILES_ACTIVE=h2` y bitácora en archivo H2.

## Consecuencias
- Secretos adicionales: `ORACLE_PASSWORD`, `ORACLE_JUDICIAL_PASSWORD`, `POC_KEK_V1` (persistencia de sobres entre reinicios).
- El primer arranque de Oracle en Compose es lento y reserva 4 GB de RAM.
- La verificación E2E previa sobre volumen H2 de auditoría debe repetirse contra Oracle antes de marcar VERIFICADO.