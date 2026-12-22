SET HEADING OFF FEEDBACK OFF PAGESIZE 0 VERIFY OFF ECHO OFF SERVEROUTPUT ON
WHENEVER SQLERROR EXIT SQL.SQLCODE
DECLARE
  v BLOB;
  len INTEGER;
  lastb RAW(1);
BEGIN
  SELECT dv.contenido INTO v
    FROM documento d
    JOIN documento_version dv ON dv.id_documento_version = d.id_version_vigente
   WHERE d.id_documento = 'b35274ea-eb6d-4b53-93ce-96e1b13d7548'
     FOR UPDATE;
  len := DBMS_LOB.GETLENGTH(v);
  lastb := DBMS_LOB.SUBSTR(v, 1, len);
  DBMS_LOB.WRITE(v, 1, len, UTL_RAW.BIT_XOR(lastb, HEXTORAW('FF')));
  COMMIT;
  DBMS_OUTPUT.PUT_LINE('TAMPER=OK;LEN=' || len);
END;
/
EXIT
