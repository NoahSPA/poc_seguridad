WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
SET SERVEROUTPUT ON
DECLARE
  v_doc crypto_caso.doc_id%TYPE := LOWER(REGEXP_REPLACE(RAWTOHEX(SYS_GUID()),
    '(.{8})(.{4})(.{4})(.{4})(.{12})','\1-\2-\3-\4-\5'));
  v_rit crypto_caso.rit%TYPE := SUBSTR(RAWTOHEX(SYS_GUID()),1,16);
  v_state crypto_activacion.estado%TYPE;
  v_status USER_OBJECTS.STATUS%TYPE;
  v_count NUMBER;
BEGIN
  IF SYS_CONTEXT('USERENV','CON_NAME') <> 'CRYPTOPDB'
     OR SYS_CONTEXT('USERENV','CURRENT_SCHEMA') <> 'CRYPTO_OWNER' THEN
    RAISE_APPLICATION_ERROR(-20001,'Se requiere CRYPTOPDB y CRYPTO_OWNER');
  END IF;
  SELECT estado INTO v_state FROM crypto_activacion WHERE id=1 FOR UPDATE WAIT 4;
  IF v_state <> 'CLOSED' THEN
    RAISE_APPLICATION_ERROR(-20002,'El ensayo requiere la activación cerrada');
  END IF;
  FOR v_trigger IN (
    SELECT trigger_name FROM all_triggers WHERE owner='CRYPTO_OWNER' AND status='ENABLED'
      AND trigger_name IN ('CRYPTO_DOCUMENTO_ACTIVACION','CRYPTO_ACTIVACION_MONOTONA')
  ) LOOP
    SELECT status INTO v_status FROM all_objects WHERE owner='CRYPTO_OWNER'
      AND object_name=v_trigger.trigger_name AND object_type='TRIGGER';
    IF v_status <> 'VALID' THEN
      RAISE_APPLICATION_ERROR(-20003,'Trigger inválido');
    END IF;
  END LOOP;
  SELECT COUNT(*) INTO v_count FROM all_triggers WHERE owner='CRYPTO_OWNER' AND status='ENABLED'
    AND trigger_name IN ('CRYPTO_DOCUMENTO_ACTIVACION','CRYPTO_ACTIVACION_MONOTONA');
  IF v_count <> 2 THEN RAISE_APPLICATION_ERROR(-20003,'Trigger ausente'); END IF;
  INSERT INTO crypto_caso(rit,doc_id,escritor) VALUES(v_rit,v_doc,'fixture');
  BEGIN
    INSERT INTO crypto_documento(doc_id,version_contenido,formato,alias_kek,version_kek,dek_envuelta,nonce,
      contenido,solicitud,decision_id)
    VALUES(v_doc,1,1,'unijud-reservados',1,'fixture',HEXTORAW('000000000000000000000000'),EMPTY_BLOB(),v_doc,v_doc);
    RAISE_APPLICATION_ERROR(-20004,'La escritura cerrada se aceptó');
  EXCEPTION WHEN OTHERS THEN
    IF SQLCODE <> -20038 THEN RAISE; END IF;
  END;
  BEGIN
    DELETE FROM crypto_activacion WHERE id=1;
    RAISE_APPLICATION_ERROR(-20005,'La eliminación de activación se aceptó');
  EXCEPTION WHEN OTHERS THEN
    IF SQLCODE <> -20039 THEN RAISE; END IF;
  END;
  BEGIN
    UPDATE crypto_activacion SET estado='ACTIVE' WHERE id=1;
    RAISE_APPLICATION_ERROR(-20006,'La reactivación sin nueva secuencia se aceptó');
  EXCEPTION WHEN OTHERS THEN
    IF SQLCODE <> -20039 THEN RAISE; END IF;
  END;
  ROLLBACK;
  SELECT COUNT(*) INTO v_count FROM crypto_documento WHERE doc_id=v_doc;
  IF v_count <> 0 THEN RAISE_APPLICATION_ERROR(-20007,'Persistió una escritura de prueba'); END IF;
  SELECT COUNT(*) INTO v_count FROM dba_tab_privs WHERE owner='CRYPTO_OWNER'
    AND table_name='CRYPTO_DOCUMENTO' AND grantee='CRYPTO_REWRAP';
  IF v_count <> 0 THEN RAISE_APPLICATION_ERROR(-20008,'Privilegio directo de rewrap'); END IF;
  SELECT COUNT(*) INTO v_count FROM dba_col_privs WHERE owner='CRYPTO_OWNER'
    AND table_name='CRYPTO_DOCUMENTO' AND grantee='CRYPTO_REWRAP';
  IF v_count <> 0 THEN RAISE_APPLICATION_ERROR(-20008,'Privilegio directo de columna de rewrap'); END IF;
  SELECT COUNT(*) INTO v_count FROM dba_col_privs WHERE owner='CRYPTO_OWNER'
    AND table_name='CRYPTO_REWRAP_METADATA' AND grantee='CRYPTO_REWRAP' AND privilege='UPDATE';
  IF v_count <> 3 THEN RAISE_APPLICATION_ERROR(-20009,'Privilegios de vista inesperados'); END IF;
  SELECT COUNT(*) INTO v_count FROM all_tab_columns WHERE owner='CRYPTO_OWNER' AND table_name='CRYPTO_REWRAP_METADATA'
    AND column_name IN ('CONTENIDO','NONCE');
  IF v_count <> 0 THEN RAISE_APPLICATION_ERROR(-20010,'Vista con acceso al contenido'); END IF;
  DBMS_OUTPUT.PUT_LINE('PASS: cerrado, escritura denegada, fila protegida, secuencia requerida, rollback sin filas.');
  DBMS_OUTPUT.PUT_LINE('PASS: rewrap restringido a los metadatos.');
END;
/
EXIT SUCCESS
