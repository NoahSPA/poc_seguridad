SET PAGESIZE 100 LINESIZE 200 HEADING ON
SELECT grantee, privilege FROM user_tab_privs_made WHERE table_name = 'AUDITORIA_SEGURIDAD';
SELECT COUNT(*) AS eventos FROM auditoria_seguridad;
EXIT
