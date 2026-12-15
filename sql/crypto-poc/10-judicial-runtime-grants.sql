WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
-- Ejecutar como JUDICIAL_OWNER después de validar las migraciones Flyway.
BEGIN
  IF SYS_CONTEXT('USERENV','CURRENT_SCHEMA') <> 'JUDICIAL_OWNER'
     OR SYS_CONTEXT('USERENV','CON_NAME') <> 'CRYPTOPDB' THEN
    RAISE_APPLICATION_ERROR(-20001,'Se requiere CRYPTOPDB y JUDICIAL_OWNER');
  END IF;
END;
/
GRANT SELECT, INSERT ON causa_publica TO unijud_app;
GRANT SELECT, INSERT ON causa_restringida TO unijud_app;
GRANT SELECT, INSERT ON causa_rit TO unijud_app;
GRANT SELECT ON perfil_judicial TO unijud_app;
GRANT SELECT ON perfil_auditor TO unijud_app;
GRANT SELECT ON perfil_simulacion TO unijud_app;
GRANT SELECT ON dispositivo_auditoria_sintetico TO unijud_app;
