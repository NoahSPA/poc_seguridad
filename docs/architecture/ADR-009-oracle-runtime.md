# ADR-009 — Runtime judicial y bitácora en Oracle 19c

## Estado

**Aprobado** · 16 de diciembre de 2026. Vigente para el runtime Oracle de la PoC desde el corte Docker del 10 de diciembre de 2026.

## Contexto
La PoC debe operar con Oracle 19c en el runtime aislado. Las referencias históricas a H2 describen ejecuciones anteriores y no el runtime vigente.

## Decisión
- **Runtime de la PoC:** solo Oracle 19c aislado (`UNIJUDPDB`) con `UNIJUD_APP` (Flyway en `db/migration-oracle`) y esquema `AUDIT_OWNER` con cuentas `AUDIT_WRITER` / `AUDIT_READER`.
- **Docker:** el contenedor `app` usa el nombre de servicio `oracle:1521` dentro de la red Compose. **Cliente/JAR desde el host:** usa el listener publicado en `127.0.0.1:1521` o la IP de la máquina que exponga el puerto (por ejemplo `192.168.1.32:1521`). `scripts/start.ps1` fija el perfil `oracle` y lee los secretos de `.poc/docker-secrets`. No abre otra base.
- **Pruebas automatizadas:** la suite Maven sigue ejecutándose con un motor embebido de alcance `test`. Ese motor no entra en el JAR ni en el arranque. Pasar la suite al Oracle aislado queda pendiente y no se declara hecho.

## Consecuencias
- Secretos adicionales: `ORACLE_PASSWORD`, `ORACLE_JUDICIAL_PASSWORD`, `POC_KEK_V1` (persistencia de sobres entre reinicios).
- El primer arranque de Oracle en Compose es lento y reserva 4 GB de RAM.
- G1 verificó los builds limpios y UC-01 por HTTPS en un PDB Oracle 19c nuevo. La creación de la CDB con Compose y la entrega reservada con auditoría durable en Oracle requieren evidencia adicional. [G1 Oracle](../../evidence/g1/ORACLE.md)
- `AUDIT_WRITER` y `AUDIT_READER` requieren `CREATE SYNONYM` para los alias privados que crea el inicializador. El acceso a cada tabla depende de los privilegios de objeto. [Oracle CREATE SYNONYM](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CREATE-SYNONYM.html)
