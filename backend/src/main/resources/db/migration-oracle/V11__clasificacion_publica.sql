-- La clasificación pública es una opción explícita del alta de causas.
-- No modifica columnas cifradas ni datos de expedientes.
MERGE INTO clasificacion_seguridad destino
USING (SELECT '00000000-0000-0000-0000-0000000000f5' AS id_clasificacion,
              'PUBLICA' AS codigo,
              'Causa de acceso público' AS descripcion
         FROM dual) origen
   ON (destino.codigo = origen.codigo)
 WHEN NOT MATCHED THEN
   INSERT (id_clasificacion, codigo, descripcion)
   VALUES (origen.id_clasificacion, origen.codigo, origen.descripcion);
