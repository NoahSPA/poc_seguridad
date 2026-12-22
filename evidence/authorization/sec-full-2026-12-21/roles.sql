SET HEADING OFF FEEDBACK OFF PAGESIZE 0 VERIFY OFF ECHO OFF
SELECT u.subject || '|' || p.codigo
  FROM usuario u
  JOIN usuario_rol ur ON ur.id_usuario = u.id_usuario AND ur.fin IS NULL AND ur.revocado_en IS NULL
  JOIN rol_permiso rp ON rp.id_rol = ur.id_rol AND rp.fin IS NULL
  JOIN permiso p ON p.id_permiso = rp.id_permiso
 WHERE u.subject IN ('tramitador-demo', 'ingresador-demo', 'tribunal-demo', 'seguridad-demo', 'auditor-demo')
   AND (p.codigo LIKE 'CAUSA%' OR p.codigo LIKE 'DOCUMENTO%')
 ORDER BY 1;
EXIT
