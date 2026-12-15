WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
-- Las cuentas runtime y mantenimiento deben existir y tener CREATE SESSION.
GRANT SELECT ON crypto_owner.crypto_caso TO unijud_app;
GRANT SELECT, INSERT ON crypto_owner.crypto_documento TO unijud_app;
GRANT SELECT ON crypto_owner.crypto_documento TO crypto_rewrap;
GRANT UPDATE (dek_envuelta,version_kek,revision) ON crypto_owner.crypto_documento TO crypto_rewrap;
