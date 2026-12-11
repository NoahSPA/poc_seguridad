-- Ejecutar como AUDIT_OWNER (o AUDIT_READER solo lectura) en unijudpdb.

SET LINESIZE 100 FEEDBACK ON

SELECT COUNT(*) AS eventos FROM evento_auditoria;
SELECT COUNT(*) AS delegaciones FROM delegacion_causa;
SELECT COUNT(*) AS revocaciones FROM revocacion_delegacion;