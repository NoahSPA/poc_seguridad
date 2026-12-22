-- Batería de consultas para mostrar el modelo de seguridad.
-- Solo lectura. Ejecutar conectado a la base sintética de la PoC.

-- 1) Ver las reglas de acceso, incluyendo las revocadas.
SELECT id_regla,
       id_causa,
       id_usuario,
       efecto,
       inicio,
       fin,
       revocado_en,
       revocante,
       otorgante
FROM regla_acceso
ORDER BY inicio DESC;

-- 1 bis) Misma información, pero traduciendo las claves foráneas principales.
-- El ID de usuario se acompaña con su subject. La causa se acompaña con su estado,
-- clasificación y tribunal. El RIT no se descifra en SQL porque está cifrado.
SELECT ra.id_regla,
       ra.id_causa,
       cv.id_estado_causa AS estado_causa,
       cv.id_clasificacion AS clasificacion_causa,
       cv.id_tribunal AS tribunal_causa,
       u.subject AS usuario,
       ra.efecto,
       ra.inicio,
       ra.fin,
       ra.revocado_en,
       otorgante.subject AS otorgado_por,
       revocante.subject AS revocado_por
FROM regla_acceso ra
LEFT JOIN usuario u ON u.id_usuario = ra.id_usuario
LEFT JOIN usuario otorgante ON otorgante.id_usuario = ra.otorgante
LEFT JOIN usuario revocante ON revocante.id_usuario = ra.revocante
LEFT JOIN causa c ON c.id_causa = ra.id_causa
LEFT JOIN causa_version cv
       ON cv.id_causa = c.id_causa
      AND cv.id_causa_version = c.id_version_vigente
ORDER BY ra.inicio DESC;

-- 2) Ver solo las reglas que están vigentes en este momento.
SELECT id_regla,
       id_causa,
       id_usuario,
       efecto,
       inicio,
       fin
FROM regla_acceso
WHERE revocado_en IS NULL
  AND inicio <= CURRENT_TIMESTAMP
  AND (fin IS NULL OR fin > CURRENT_TIMESTAMP)
ORDER BY inicio DESC;

-- 3) Buscar el permiso vigente de un usuario sobre una causa.
-- Cambiar los valores de ejemplo por los de la demo.
SELECT id_regla,
       efecto,
       inicio,
       fin,
       revocado_en
FROM regla_acceso
WHERE id_causa = 'CAUSA-DEMO'
  AND id_usuario = 'USUARIO-DEMO'
  AND revocado_en IS NULL
  AND inicio <= CURRENT_TIMESTAMP
  AND (fin IS NULL OR fin > CURRENT_TIMESTAMP);

-- 4) Mostrar las reglas que ya no autorizan por vencimiento o revocación.
SELECT id_regla,
       id_causa,
       id_usuario,
       efecto,
       inicio,
       fin,
       revocado_en,
       CASE
           WHEN revocado_en IS NOT NULL THEN 'REVOCADA'
           WHEN fin IS NOT NULL AND fin <= CURRENT_TIMESTAMP THEN 'VENCIDA'
           WHEN inicio > CURRENT_TIMESTAMP THEN 'AÚN NO INICIA'
           ELSE 'VIGENTE'
       END AS estado_regla
FROM regla_acceso
ORDER BY inicio DESC;

-- 5) Resumen de reglas por efecto y estado de revocación.
SELECT efecto,
       CASE WHEN revocado_en IS NULL THEN 'ABIERTA' ELSE 'REVOCADA' END AS estado,
       COUNT(*) AS cantidad
FROM regla_acceso
GROUP BY efecto,
         CASE WHEN revocado_en IS NULL THEN 'ABIERTA' ELSE 'REVOCADA' END
ORDER BY efecto, estado;

-- 6) Ver la bitácora de auditoría más reciente.
SELECT ocurrido_en,
       actor,
       accion,
       resultado,
       id_recurso,
       correlacion,
       decision_id
FROM auditoria_seguridad
ORDER BY ocurrido_en DESC
FETCH FIRST 20 ROWS ONLY;

-- 7) Ver cuándo se creó y revocó una concesión.
SELECT ocurrido_en,
       actor,
       accion,
       resultado,
       id_recurso,
       motivo
FROM auditoria_seguridad
WHERE accion IN ('GRANT_CREATED', 'GRANT_REVOKED')
ORDER BY ocurrido_en DESC;

-- 8) Buscar denegaciones recientes.
SELECT ocurrido_en,
       actor,
       accion,
       resultado,
       motivo,
       correlacion
FROM auditoria_seguridad
WHERE resultado = 'DENY'
ORDER BY ocurrido_en DESC
FETCH FIRST 20 ROWS ONLY;

-- 9) Mostrar cómo ve la base un documento reservado.
-- Esta consulta debe devolver el sobre cifrado, no el texto original.
-- El nombre exacto de la columna de contenido puede variar entre perfiles;
-- en el modelo de datos se representa como ciphertext/contenido protegido.
SELECT dv.id_documento_version,
       dv.id_documento,
       dv.num_version,
       dv.ciphertext,
       dv.nonce,
       dv.dek_envuelta,
       dv.id_clave,
       dv.version_kek,
       dv.version_aad
FROM documento_version dv
ORDER BY dv.id_documento, dv.num_version DESC;

-- Qué se debe mostrar durante la demo:
-- ciphertext: bytes sin el texto original.
-- nonce: valor usado una sola vez en AES-GCM.
-- dek_envuelta: DEK protegida por la KEK.
-- version_kek/version_aad: versiones necesarias para interpretar el sobre.
-- El descifrado ocurre después de autorizar, dentro del servidor.

-- 10) UC-07: contexto que sí queda persistido en cada evento.
-- La sesión se valida durante el registro, pero no tiene columna propia en la tabla.
SELECT a.ocurrido_en, u.subject AS actor, a.accion, a.id_recurso,
       a.resultado, a.ip_origen, a.dispositivo_ref AS dispositivo,
       a.agente AS user_agent, a.correlacion AS request_id, a.motivo
FROM auditoria_seguridad a
LEFT JOIN usuario u ON u.id_usuario = a.actor
ORDER BY a.ocurrido_en DESC
FETCH FIRST 20 ROWS ONLY;

-- 11) UC-07: comprobar el permiso que restringe la pesquisa al rol auditor.
SELECT u.subject, r.codigo AS rol, p.codigo AS permiso,
       u.estado AS estado_usuario, p.estado AS estado_permiso
FROM usuario u
JOIN usuario_rol ur ON ur.id_usuario = u.id_usuario
JOIN rol r ON r.id_rol = ur.id_rol
JOIN rol_permiso rp ON rp.id_rol = r.id_rol
JOIN permiso p ON p.id_permiso = rp.id_permiso
WHERE u.proveedor = 'POC' AND u.subject = 'auditor-demo'
  AND u.estado = 'ACTIVO' AND ur.fin IS NULL AND ur.revocado_en IS NULL
  AND rp.fin IS NULL AND p.codigo = 'AUDITORIA_CONSULTAR'
  AND p.estado = 'ACTIVO';

-- 12) UC-07: la consulta de auditoría también deja un evento.
SELECT ocurrido_en, actor, accion, resultado, motivo, correlacion
FROM auditoria_seguridad
WHERE accion = 'AUDIT_QUERY_EXECUTED'
ORDER BY ocurrido_en DESC
FETCH FIRST 20 ROWS ONLY;

-- Frase para la demo:
-- La tabla conserva la historia; la decisión usa solo la regla que coincide,
-- está vigente y no fue revocada. La auditoría muestra qué ocurrió después.
