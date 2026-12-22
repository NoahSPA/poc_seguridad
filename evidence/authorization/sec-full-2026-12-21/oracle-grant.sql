SET HEADING OFF FEEDBACK OFF PAGESIZE 0 VERIFY OFF ECHO OFF
SELECT 'ALLOW_ABIERTOS=' || COUNT(*)
  FROM regla_acceso ra
  JOIN usuario u ON u.id_usuario = ra.id_usuario
 WHERE u.subject = 'lector-laboral'
   AND ra.efecto = 'ALLOW'
   AND ra.revocado_en IS NULL
   AND (ra.fin IS NULL OR ra.fin > SYSTIMESTAMP);
SELECT 'ALLOW_RECIENTES=' || COUNT(*)
  FROM regla_acceso ra
  JOIN usuario u ON u.id_usuario = ra.id_usuario
 WHERE u.subject = 'lector-laboral'
   AND ra.efecto = 'ALLOW';
EXIT
