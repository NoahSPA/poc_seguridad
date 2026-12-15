WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
SET SERVEROUTPUT ON
-- Ejecutar mientras otra sesión mantiene la fila CLOSED bloqueada sin confirmar.
DECLARE
  v_doc crypto_caso.doc_id%TYPE := RAWTOHEX(SYS_GUID());
  v_rit crypto_caso.rit%TYPE := SUBSTR(v_doc,1,16);
  v_state crypto_activacion.estado%TYPE;
BEGIN
  IF SYS_CONTEXT('USERENV','CON_NAME') <> 'CRYPTOPDB'
     OR SYS_CONTEXT('USERENV','CURRENT_SCHEMA') <> 'CRYPTO_OWNER' THEN
    RAISE_APPLICATION_ERROR(-20001,'Se requiere CRYPTOPDB y CRYPTO_OWNER');
  END IF;
  SELECT estado INTO v_state FROM crypto_activacion WHERE id=1;
  IF v_state <> 'CLOSED' THEN
    RAISE_APPLICATION_ERROR(-20002,'El ensayo requiere la activación cerrada');
  END IF;
  INSERT INTO crypto_caso(rit,doc_id,escritor) VALUES(v_rit,v_doc,'fixture');
  BEGIN
    INSERT INTO crypto_documento(doc_id,version_contenido,formato,alias_kek,version_kek,dek_envuelta,nonce,
      contenido,solicitud,decision_id)
    VALUES(v_doc,1,1,'unijud-reservados',1,'fixture',HEXTORAW('000000000000000000000000'),EMPTY_BLOB(),v_doc,v_doc);
    RAISE_APPLICATION_ERROR(-20011,'La escritura contenciosa se aceptó');
  EXCEPTION WHEN OTHERS THEN
    IF SQLCODE <> -30006 THEN RAISE; END IF;
  END;
  ROLLBACK;
  DBMS_OUTPUT.PUT_LINE('PASS: la segunda sesión espera el lock Oracle y revierte tras el timeout.');
END;
/
EXIT SUCCESS
