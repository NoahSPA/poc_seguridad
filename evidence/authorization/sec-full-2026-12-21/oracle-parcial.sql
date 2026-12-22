SET HEADING OFF FEEDBACK OFF PAGESIZE 0 VERIFY OFF ECHO OFF LINESIZE 200
SELECT 'DELTA_MIN=' || ROUND((CAST(fin AS DATE) - CAST(SYSTIMESTAMP AS DATE)) * 1440)
  FROM (
    SELECT ra.fin FROM regla_acceso ra
    JOIN usuario u ON u.id_usuario = ra.id_usuario
    WHERE u.subject = 'lector-laboral' AND ra.efecto = 'ALLOW'
    ORDER BY ra.inicio DESC
  ) WHERE ROWNUM = 1;
SELECT 'INGRESADOR_TRIBUNAL=' || t.codigo
  FROM usuario u
  JOIN usuario_tribunal ut ON ut.id_usuario = u.id_usuario AND ut.fin IS NULL
  JOIN tribunal t ON t.id_tribunal = ut.id_tribunal
 WHERE u.subject = 'ingresador-demo';
SELECT 'RUNTIME_SELECT_DOC=' || COUNT(*)
  FROM all_tab_privs
 WHERE grantee = 'UNIJUD_RUNTIME' AND table_name IN ('DOCUMENTO', 'DOCUMENTO_VERSION') AND privilege = 'SELECT';
EXIT
