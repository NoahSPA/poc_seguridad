-- Aplicado el 15-12-2026 en UNIJUDPDB, como UNIJUD_APP.
-- Ocho tablas Flyway V1-V6 pasaron a OLD_. El modelo 1.0,
-- flyway_schema_history, AUDIT_OWNER y CRYPTO_OWNER no se tocaron.
-- UNIJUD_APP no tiene CREATE SYNONYM (ORA-01031). Los sinonimos
-- se crearon con SYS, sin otorgar ese privilegio a UNIJUD_APP.
-- No esta en el classpath de Flyway. No contiene DROP ni TRUNCATE.
-- No reejecutar: los nombres originales ya son sinonimos.

ALTER TABLE causa_publica RENAME TO old_causa_publica;
ALTER TABLE causa_restringida RENAME TO old_causa_restringida;
ALTER TABLE causa_rit RENAME TO old_causa_rit;
ALTER TABLE perfil_judicial RENAME TO old_perfil_judicial;
ALTER TABLE perfil_auditor RENAME TO old_perfil_auditor;
ALTER TABLE perfil_simulacion RENAME TO old_perfil_simulacion;
ALTER TABLE dispositivo_auditoria_sintetico RENAME TO old_dispositivo_auditoria_sintetico;
ALTER TABLE documento_reservado RENAME TO old_documento_reservado;

-- Como SYS, en el esquema UNIJUD_APP:
-- CREATE SYNONYM unijud_app.causa_publica FOR unijud_app.old_causa_publica;
-- CREATE SYNONYM unijud_app.causa_restringida FOR unijud_app.old_causa_restringida;
-- CREATE SYNONYM unijud_app.causa_rit FOR unijud_app.old_causa_rit;
-- CREATE SYNONYM unijud_app.perfil_judicial FOR unijud_app.old_perfil_judicial;
-- CREATE SYNONYM unijud_app.perfil_auditor FOR unijud_app.old_perfil_auditor;
-- CREATE SYNONYM unijud_app.perfil_simulacion FOR unijud_app.old_perfil_simulacion;
-- CREATE SYNONYM unijud_app.dispositivo_auditoria_sintetico FOR unijud_app.old_dispositivo_auditoria_sintetico;
-- CREATE SYNONYM unijud_app.documento_reservado FOR unijud_app.old_documento_reservado;
