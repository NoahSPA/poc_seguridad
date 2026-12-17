SET PAGESIZE 50 LINESIZE 240 HEADING ON
SELECT accion, resultado, motivo,
       RAWTOHEX(decision_id) AS decision_id,
       RAWTOHEX(id_recurso) AS id_recurso,
       RAWTOHEX(correlacion) AS correlacion
FROM auditoria_seguridad
WHERE correlacion = HEXTORAW('C757D7D4C1404EC0877F12E5C3C7D1B6');
EXIT
