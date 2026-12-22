SET HEADING OFF FEEDBACK OFF PAGESIZE 0 VERIFY OFF ECHO OFF
WHENEVER SQLERROR CONTINUE
SELECT column_name || '=' || data_type || ':' || data_length
  FROM user_tab_columns
 WHERE table_name = 'DOCUMENTO_VERSION'
 ORDER BY column_id;
SELECT 'CLAVE=' || id_clave || ';VER=' || version_kek
  FROM documento_version dv
  JOIN documento d ON d.id_version_vigente = dv.id_documento_version
 WHERE d.id_documento = 'b35274ea-eb6d-4b53-93ce-96e1b13d7548';
SELECT 'RUNTIME_USER=' || COUNT(*) FROM all_users WHERE username = 'UNIJUD_RUNTIME';
EXIT
