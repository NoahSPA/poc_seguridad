WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
BEGIN
  IF SYS_CONTEXT('USERENV','CURRENT_SCHEMA') <> 'CRYPTO_OWNER'
     OR SYS_CONTEXT('USERENV','CON_NAME') <> 'CRYPTOPDB' THEN
    RAISE_APPLICATION_ERROR(-20001,'Se requiere CRYPTOPDB y CRYPTO_OWNER');
  END IF;
END;
/
CREATE VIEW crypto_rewrap_metadata AS
  SELECT doc_id,version_contenido,version_kek,dek_envuelta,revision
    FROM crypto_documento;
GRANT SELECT ON crypto_owner.crypto_rewrap_metadata TO crypto_rewrap;
GRANT UPDATE (dek_envuelta,version_kek,revision) ON crypto_owner.crypto_rewrap_metadata TO crypto_rewrap;
REVOKE SELECT, UPDATE ON crypto_owner.crypto_documento FROM crypto_rewrap;
