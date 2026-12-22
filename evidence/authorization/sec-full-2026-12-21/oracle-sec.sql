SET HEADING OFF FEEDBACK OFF PAGESIZE 0 VERIFY OFF ECHO OFF
WHENEVER SQLERROR CONTINUE
SELECT 'AUDITOR_ROLES=' || LISTAGG(r.codigo, ',') WITHIN GROUP (ORDER BY r.codigo)
  FROM usuario u
  JOIN usuario_rol ur ON ur.id_usuario = u.id_usuario AND ur.fin IS NULL AND ur.revocado_en IS NULL
  JOIN rol r ON r.id_rol = ur.id_rol
 WHERE u.subject = 'auditor-demo';
SELECT 'AUDITOR_PERM=' || COUNT(*)
  FROM usuario u
  JOIN usuario_rol ur ON ur.id_usuario = u.id_usuario AND ur.fin IS NULL AND ur.revocado_en IS NULL
  JOIN rol_permiso rp ON rp.id_rol = ur.id_rol AND rp.fin IS NULL
  JOIN permiso p ON p.id_permiso = rp.id_permiso
 WHERE u.subject = 'auditor-demo' AND p.codigo = 'AUDITORIA_CONSULTAR';
SELECT 'DOC_LEN=' || NVL(DBMS_LOB.GETLENGTH(dv.contenido),0) || ';DEK_LEN=' || NVL(LENGTH(dv.dek_envuelta),0) || ';NONCE_LEN=' || NVL(LENGTH(dv.nonce),0)
  FROM documento d
  JOIN documento_version dv ON dv.id_documento_version = d.id_version_vigente
 WHERE d.id_documento = 'b35274ea-eb6d-4b53-93ce-96e1b13d7548';
SELECT 'PLAINTEXT_HIT=' || COUNT(*)
  FROM documento d
  JOIN documento_version dv ON dv.id_documento_version = d.id_version_vigente
 WHERE d.id_documento = 'b35274ea-eb6d-4b53-93ce-96e1b13d7548'
   AND DBMS_LOB.INSTR(dv.contenido, UTL_RAW.CAST_TO_RAW('SEC-REST-')) > 0;
SELECT 'AUDIT_COUNT=' || COUNT(*) FROM auditoria_seguridad;
EXIT
