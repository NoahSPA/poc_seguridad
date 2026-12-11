-- Ejecutar conectado como UNIJUD_APP en servicio unijudpdb (sin SYSDBA).
-- Tras el primer arranque de la PoC con perfil oracle, Flyway debe dejar migraciones y fixtures.

SET LINESIZE 120 PAGESIZE 50 FEEDBACK ON

PROMPT === Tablas del esquema judicial (UNIJUD_APP) ===
SELECT table_name FROM user_tables ORDER BY 1;

PROMPT === Flyway ===
SELECT version, description, success
FROM flyway_schema_history
ORDER BY installed_rank;

PROMPT === Fixtures judiciales (esperado tras Flyway: 2 publicas, 2 restringidas, perfiles, etc.) ===
SELECT 'causa_publica' AS origen, COUNT(*) AS filas FROM causa_publica
UNION ALL SELECT 'causa_restringida', COUNT(*) FROM causa_restringida
UNION ALL SELECT 'perfil_judicial', COUNT(*) FROM perfil_judicial
UNION ALL SELECT 'documento_reservado', COUNT(*) FROM documento_reservado
UNION ALL SELECT 'perfil_auditor', COUNT(*) FROM perfil_auditor
UNION ALL SELECT 'perfil_simulacion', COUNT(*) FROM perfil_simulacion;

PROMPT === Muestra consulta publica (debe existir C-100-2026) ===
SELECT rit, tipo_procedimiento, estado FROM causa_publica ORDER BY rit;

PROMPT === Documentos cifrados (0 hasta POC_CRYPTO_SEED_FIXTURES en arranque app) ===
SELECT rit, version_contenido, version_kek FROM documento_reservado ORDER BY rit;