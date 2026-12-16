-- Cuentas sintéticas del modelo 1.0. CURRENT_SCHEMA = UNIJUD_APP.
-- Sin claves ni TOTP. Idempotente. No toca el catálogo ya sembrado.
-- soporte-demo no se crea: deja de ser criterio de aceptación.

WHENEVER SQLERROR EXIT FAILURE ROLLBACK

INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
SELECT HEXTORAW('00000000000000000000000000000021'), 'POC', 'consulta-demo', 'ACTIVO',
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE proveedor = 'POC' AND subject = 'consulta-demo');

INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
SELECT HEXTORAW('00000000000000000000000000000022'), 'POC', 'lector-civil', 'ACTIVO',
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE proveedor = 'POC' AND subject = 'lector-civil');

INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
SELECT HEXTORAW('00000000000000000000000000000023'), 'POC', 'lector-laboral', 'ACTIVO',
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE proveedor = 'POC' AND subject = 'lector-laboral');

INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
SELECT HEXTORAW('00000000000000000000000000000024'), 'POC', 'auditor-demo', 'ACTIVO',
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE proveedor = 'POC' AND subject = 'auditor-demo');

INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
SELECT HEXTORAW('00000000000000000000000000000025'), 'POC', 'admin-demo', 'ACTIVO',
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE proveedor = 'POC' AND subject = 'admin-demo');

INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
SELECT HEXTORAW('00000000000000000000000000000026'), 'POC', 'seguridad-demo', 'ACTIVO',
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE proveedor = 'POC' AND subject = 'seguridad-demo');

INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
SELECT HEXTORAW('00000000000000000000000000000027'), 'POC', 'tribunal-demo', 'ACTIVO',
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE proveedor = 'POC' AND subject = 'tribunal-demo');

INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
SELECT HEXTORAW('00000000000000000000000000000028'), 'POC', 'ingresador-demo', 'ACTIVO',
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE proveedor = 'POC' AND subject = 'ingresador-demo');

INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
SELECT HEXTORAW('00000000000000000000000000000029'), 'POC', 'tramitador-demo', 'ACTIVO',
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM usuario WHERE proveedor = 'POC' AND subject = 'tramitador-demo');

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000031'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'CONSULTOR'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A8')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'consulta-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_rol ur
      WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito
        AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000032'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'JUEZ'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A8')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'lector-civil'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_rol ur
      WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito
        AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000033'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'JUEZ'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A9')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'lector-laboral'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_rol ur
      WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito
        AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000034'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'AUDITOR'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A1')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'auditor-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_rol ur
      WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito
        AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000035'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'ADMINISTRADOR_SISTEMA'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A1')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'admin-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_rol ur
      WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito
        AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000036'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'ADMINISTRADOR_SEGURIDAD'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A1')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'seguridad-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_rol ur
      WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito
        AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000037'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'ADMINISTRADOR_TRIBUNAL'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A8')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'tribunal-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_rol ur
      WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito
        AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000038'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'INGRESADOR'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A8')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'ingresador-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_rol ur
      WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito
        AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000039'), u.id_usuario, r.id_rol, a.id_ambito,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN rol r ON r.codigo = 'TRAMITADOR'
JOIN ambito a ON a.id_ambito = HEXTORAW('000000000000000000000000000000A8')
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'tramitador-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_rol ur
      WHERE ur.id_usuario = u.id_usuario AND ur.id_rol = r.id_rol AND ur.id_ambito = a.id_ambito
        AND ur.fin IS NULL AND ur.revocado_en IS NULL);

INSERT INTO usuario_tribunal (id_usuario_tribunal, id_usuario, id_tribunal, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000041'), u.id_usuario, t.id_tribunal,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN tribunal t ON t.codigo = 'CIVIL-01'
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'consulta-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_tribunal ut
      WHERE ut.id_usuario = u.id_usuario AND ut.id_tribunal = t.id_tribunal AND ut.fin IS NULL);

INSERT INTO usuario_tribunal (id_usuario_tribunal, id_usuario, id_tribunal, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000042'), u.id_usuario, t.id_tribunal,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN tribunal t ON t.codigo = 'CIVIL-01'
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'lector-civil'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_tribunal ut
      WHERE ut.id_usuario = u.id_usuario AND ut.id_tribunal = t.id_tribunal AND ut.fin IS NULL);

INSERT INTO usuario_tribunal (id_usuario_tribunal, id_usuario, id_tribunal, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000043'), u.id_usuario, t.id_tribunal,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN tribunal t ON t.codigo = 'LABORAL-01'
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'lector-laboral'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_tribunal ut
      WHERE ut.id_usuario = u.id_usuario AND ut.id_tribunal = t.id_tribunal AND ut.fin IS NULL);

INSERT INTO usuario_tribunal (id_usuario_tribunal, id_usuario, id_tribunal, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000047'), u.id_usuario, t.id_tribunal,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN tribunal t ON t.codigo = 'CIVIL-01'
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'tribunal-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_tribunal ut
      WHERE ut.id_usuario = u.id_usuario AND ut.id_tribunal = t.id_tribunal AND ut.fin IS NULL);

INSERT INTO usuario_tribunal (id_usuario_tribunal, id_usuario, id_tribunal, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000048'), u.id_usuario, t.id_tribunal,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN tribunal t ON t.codigo = 'CIVIL-01'
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'ingresador-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_tribunal ut
      WHERE ut.id_usuario = u.id_usuario AND ut.id_tribunal = t.id_tribunal AND ut.fin IS NULL);

INSERT INTO usuario_tribunal (id_usuario_tribunal, id_usuario, id_tribunal, inicio, asignador)
SELECT HEXTORAW('00000000000000000000000000000049'), u.id_usuario, t.id_tribunal,
       TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'), s.id_usuario
FROM usuario u
JOIN tribunal t ON t.codigo = 'CIVIL-01'
JOIN usuario s ON s.id_usuario = HEXTORAW('000000000000000000000000000000FF')
WHERE u.proveedor = 'POC' AND u.subject = 'tramitador-demo'
  AND NOT EXISTS (
      SELECT 1 FROM usuario_tribunal ut
      WHERE ut.id_usuario = u.id_usuario AND ut.id_tribunal = t.id_tribunal AND ut.fin IS NULL);

COMMIT;

SELECT 'CUENTAS_POC=' || COUNT(*) FROM usuario WHERE proveedor = 'POC' AND estado = 'ACTIVO';
SELECT 'ROLES_ABIERTOS=' || COUNT(*) FROM usuario_rol ur
JOIN usuario u ON u.id_usuario = ur.id_usuario
WHERE u.proveedor = 'POC' AND ur.fin IS NULL AND ur.revocado_en IS NULL;
SELECT 'TRIBUNALES_ABIERTOS=' || COUNT(*) FROM usuario_tribunal ut
JOIN usuario u ON u.id_usuario = ut.id_usuario
WHERE u.proveedor = 'POC' AND ut.fin IS NULL;

EXIT
