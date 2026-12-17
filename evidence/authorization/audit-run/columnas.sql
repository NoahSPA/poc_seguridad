SET PAGESIZE 100 LINESIZE 200
SELECT column_name, data_type, data_length, nullable FROM user_tab_columns WHERE table_name = 'AUDITORIA_SEGURIDAD' ORDER BY column_id;
SELECT COUNT(*) FROM auditoria_seguridad;
EXIT
