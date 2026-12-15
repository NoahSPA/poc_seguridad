WHENEVER OSERROR EXIT FAILURE
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
SET SERVEROUTPUT ON
DECLARE
  doc VARCHAR2(36) := LOWER(RAWTOHEX(SYS_GUID()));
  receipt VARCHAR2(36) := LOWER(RAWTOHEX(SYS_GUID()));
  initial_iv RAW(12) := HEXTORAW('000102030405060708090a0b');
  original RAW(17) := HEXTORAW('000102030405060708090a0b0c0d0e0f10');
  counter NUMBER;
BEGIN
  IF SYS_CONTEXT('USERENV','CON_NAME') <> 'CRYPTOPDB'
    OR SYS_CONTEXT('USERENV','CURRENT_SCHEMA') <> 'CRYPTO_OWNER' THEN
    RAISE_APPLICATION_ERROR(-20001,'Se requiere CRYPTOPDB y CRYPTO_OWNER');
  END IF;
  SAVEPOINT crypto_smoke;
  INSERT INTO crypto_caso(rit,doc_id,escritor) VALUES ('T-991-2026',doc,'fixture');
  INSERT INTO crypto_documento(doc_id,version_contenido,formato,alias_kek,version_kek,dek_envuelta,nonce,contenido,solicitud,decision_id)
  VALUES(doc,1,1,'unijud-reservados',1,'fixture-no-kms-v1',initial_iv,TO_BLOB(original),receipt,receipt);
  BEGIN
    INSERT INTO crypto_documento(doc_id,version_contenido,formato,alias_kek,version_kek,dek_envuelta,nonce,contenido,solicitud,decision_id)
    VALUES(doc,2,1,'unijud-reservados',1,'fixture-no-kms-v1',initial_iv,TO_BLOB(original),receipt,receipt);
    RAISE_APPLICATION_ERROR(-20002,'Duplicado aceptado');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN NULL;
  END;
  UPDATE crypto_documento SET dek_envuelta='fixture-no-kms-v2',version_kek=2,revision=revision+1
   WHERE doc_id=doc AND version_contenido=1 AND revision=0 AND version_kek=1;
  IF SQL%ROWCOUNT <> 1 THEN RAISE_APPLICATION_ERROR(-20003,'Actualización rechazada'); END IF;
  UPDATE crypto_documento SET revision=revision+1 WHERE doc_id=doc AND revision=0;
  IF SQL%ROWCOUNT <> 0 THEN RAISE_APPLICATION_ERROR(-20004,'CAS aceptó revisión obsoleta'); END IF;
  SELECT COUNT(*) INTO counter FROM crypto_documento WHERE doc_id=doc AND nonce=initial_iv
    AND DBMS_LOB.SUBSTR(contenido,17,1)=original AND revision=1;
  IF counter <> 1 THEN RAISE_APPLICATION_ERROR(-20005,'IV o BLOB cambió'); END IF;
  ROLLBACK TO crypto_smoke;
  SELECT COUNT(*) INTO counter FROM crypto_documento WHERE doc_id=doc;
  IF counter <> 0 THEN RAISE_APPLICATION_ERROR(-20006,'Rollback incompleto'); END IF;
  DBMS_OUTPUT.PUT_LINE('PASS SQL uniqueness, CAS, unchanged IV/BLOB, rollback; zero envelopes committed');
END;
/
