WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
BEGIN
  IF SYS_CONTEXT('USERENV','CURRENT_SCHEMA') <> 'CRYPTO_OWNER'
     OR SYS_CONTEXT('USERENV','CON_NAME') <> 'CRYPTOPDB' THEN
    RAISE_APPLICATION_ERROR(-20001,'Se requiere CRYPTOPDB y CRYPTO_OWNER');
  END IF;
END;
/
CREATE TABLE crypto_activacion (
  id NUMBER(1) PRIMARY KEY CHECK (id = 1),
  estado VARCHAR2(6 BYTE) NOT NULL CHECK (estado IN ('CLOSED','ACTIVE')),
  secuencia NUMBER(19) NOT NULL CHECK (secuencia BETWEEN 0 AND 9223372036854775807),
  manifiesto_sha256 VARCHAR2(64 BYTE),
  version_kek NUMBER(10),
  expira TIMESTAMP WITH TIME ZONE,
  CONSTRAINT ck_crypto_activacion CHECK (
    estado = 'CLOSED' OR
    (secuencia > 0 AND manifiesto_sha256 IS NOT NULL AND LENGTH(manifiesto_sha256) = 64
      AND version_kek IS NOT NULL AND version_kek BETWEEN 1 AND 2147483647 AND expira IS NOT NULL)
  )
);
INSERT INTO crypto_activacion(id,estado,secuencia) VALUES (1,'CLOSED',0);
COMMIT;

-- Closing is always allowed. Reopening requires a new signed sequence.
CREATE OR REPLACE TRIGGER crypto_activacion_monotona
BEFORE DELETE OR UPDATE ON crypto_activacion FOR EACH ROW
BEGIN
  IF DELETING OR :NEW.id <> :OLD.id OR :NEW.secuencia < :OLD.secuencia
     OR (:NEW.estado = 'ACTIVE' AND (:OLD.estado <> 'CLOSED' OR :NEW.secuencia <= :OLD.secuencia)) THEN
    RAISE_APPLICATION_ERROR(-20039,'Transición de activación inválida');
  END IF;
END;
/

-- The lock belongs to the DML transaction and serializes writers, rewrap and closure across JVMs.
CREATE OR REPLACE TRIGGER crypto_documento_activacion
BEFORE INSERT OR UPDATE OF dek_envuelta,version_kek ON crypto_documento FOR EACH ROW
DECLARE
  v_estado crypto_activacion.estado%TYPE;
  v_version crypto_activacion.version_kek%TYPE;
  v_expira crypto_activacion.expira%TYPE;
BEGIN
  SELECT estado,version_kek,expira INTO v_estado,v_version,v_expira
    FROM crypto_activacion WHERE id=1 FOR UPDATE WAIT 4;
  IF v_estado <> 'ACTIVE' OR v_version <> :NEW.version_kek OR v_expira <= SYSTIMESTAMP THEN
    RAISE_APPLICATION_ERROR(-20038,'Escrituras criptográficas cerradas');
  END IF;
END;
/
GRANT SELECT ON crypto_owner.crypto_activacion TO unijud_app;
GRANT SELECT ON crypto_owner.crypto_activacion TO crypto_rewrap;
