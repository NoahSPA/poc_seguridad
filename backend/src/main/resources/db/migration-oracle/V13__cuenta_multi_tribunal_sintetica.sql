-- Cuenta sintética para demostrar selección y autorización por más de un tribunal.
-- No contiene credenciales; la clave y el TOTP se inyectan por Docker secrets.
INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
SELECT HEXTORAW('0000000000000000000000000000002A'), 'POC', 'multi-tribunal-demo', 'ACTIVO',
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE proveedor = 'POC' AND subject = 'multi-tribunal-demo');

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('0000000000000000000000000000003A'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'INGRESADOR'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A8')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'multi-tribunal-demo'
  AND NOT EXISTS (SELECT 1 FROM usuario_rol ur WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('0000000000000000000000000000003B'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'CONSULTOR'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A9')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'multi-tribunal-demo'
  AND NOT EXISTS (SELECT 1 FROM usuario_rol ur WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_tribunal (id_usuario_tribunal, id_usuario, id_tribunal, inicio, asignador)
SELECT HEXTORAW('0000000000000000000000000000004A'), u.id_usuario, t.id_tribunal,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN tribunal t ON t.codigo = 'CIVIL-01'
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'multi-tribunal-demo'
  AND NOT EXISTS (SELECT 1 FROM usuario_tribunal ut WHERE ut.id_usuario = u.id_usuario AND ut.id_tribunal = t.id_tribunal AND ut.fin IS NULL);

INSERT INTO usuario_tribunal (id_usuario_tribunal, id_usuario, id_tribunal, inicio, asignador)
SELECT HEXTORAW('0000000000000000000000000000004B'), u.id_usuario, t.id_tribunal,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN tribunal t ON t.codigo = 'LABORAL-01'
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'multi-tribunal-demo'
  AND NOT EXISTS (SELECT 1 FROM usuario_tribunal ut WHERE ut.id_usuario = u.id_usuario AND ut.id_tribunal = t.id_tribunal AND ut.fin IS NULL);

COMMIT;
