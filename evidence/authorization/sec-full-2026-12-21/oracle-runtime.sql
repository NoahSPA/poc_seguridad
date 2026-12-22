SET HEADING OFF FEEDBACK OFF PAGESIZE 0 VERIFY OFF ECHO OFF
WHENEVER SQLERROR CONTINUE
SELECT 'RUNTIME_DOC_LEN=' || NVL(DBMS_LOB.GETLENGTH(dv.contenido),0)
  FROM unijud_app.documento d
  JOIN unijud_app.documento_version dv ON dv.id_documento_version = d.id_version_vigente
 WHERE d.id_documento = 'b35274ea-eb6d-4b53-93ce-96e1b13d7548';
SELECT 'RUNTIME_PLAINTEXT_HIT=' || COUNT(*)
  FROM unijud_app.documento d
  JOIN unijud_app.documento_version dv ON dv.id_documento_version = d.id_version_vigente
 WHERE d.id_documento = 'b35274ea-eb6d-4b53-93ce-96e1b13d7548'
   AND DBMS_LOB.INSTR(dv.contenido, UTL_RAW.CAST_TO_RAW('SEC-REST-')) > 0;
EXIT
