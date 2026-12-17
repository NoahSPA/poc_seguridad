SET PAGESIZE 50 LINESIZE 220 HEADING ON
SELECT accion, resultado, motivo,
       RAWTOHEX(decision_id) AS decision_id,
       RAWTOHEX(id_recurso) AS id_recurso,
       RAWTOHEX(correlacion) AS correlacion
FROM auditoria_seguridad;
EXIT
