# Revisión de documentos y permisos

## Resultado

Estado general: **VERIFICADO para API E2E PDF; PARCIAL para visualización de navegador**.

## Frontend

- Cargar PDF: implementado en `Documentos` mediante `POST /api/v1/modelo/documentos/archivo`.
- Listar documentos: implementado; entrega identificador, versión y clasificación, sin contenido.
- Descargar: implementado mediante identificador de 32 hexadecimales.
- Visualizar: no existe como operación separada. La pantalla de descarga muestra el campo `contenido` dentro de un `<pre>`; no renderiza PDF ni valida `application/pdf` en la respuesta.
- Modificar: la pantalla/API histórica acepta texto con límite 4096; no permite modificar un PDF binario.

## Autorización en backend

| Acción | Permiso exigido | Control por solicitud | Verificación actual |
|---|---|---|---|
| Cargar documento | `DOCUMENTO_CREAR` | Sí; además tribunal, causa y DENY | Implementado; E2E pendiente |
| Listar | `DOCUMENTO_LISTAR` | Sí; además visibilidad de causa | Verificado parcialmente con `lector-civil` |
| Visualizar | No hay endpoint separado | No aplica | Brecha de contrato |
| Descargar | `DOCUMENTO_DESCARGAR` | Sí; tribunal, auditoría durable y descifrado | Verificado en suite histórica; PDF nuevo pendiente |
| Modificar | `DOCUMENTO_MODIFICAR` | Sí; tribunal y causa | Solo texto; PDF pendiente |

La matriz automatizada global registra 84 casos y 0 fallos, pero fue ejecutada antes de incorporar la ruta multipart. La nueva prueba E2E específica sí demuestra carga/listado/descarga autorizados y las tres denegaciones con `auditor-demo`.

## Oracle

El DDL esperado sí contempla almacenamiento adecuado:

- `documento` para identidad, causa, creador y versión vigente.
- `documento_version` con `contenido BLOB`, `nombre_cifrado BLOB`, nonce, DEK envuelta, clave, versión KEK, formato y clasificación.
- restricciones de unicidad y claves foráneas para causa, versión, clave, clasificación y actor.
- `recurso_protegido` para enlazar el documento al árbol de autorización.

Sin embargo, el despliegue real no queda demostrado por el repositorio: las migraciones Oracle versionadas no crean las tablas del modelo 1.0 (`documento` y `documento_version`) y `scripts/data-governance.ps1 verify` informó `deployed: NO_VERIFICADO`. Por tanto, la BD está preparada en el DDL de referencia, pero no se puede declarar verificada en Oracle hasta ejecutar una inspección de solo lectura y registrar el snapshot desplegado.

## Trabajo pendiente para cerrar

1. Actualizar OpenAPI, runtime y matriz para `POST /api/v1/modelo/documentos/archivo`.
2. Repetir el flujo visual del navegador después de aceptar el certificado local efímero.
3. Implementar visualización PDF explícita o declarar formalmente que visualizar equivale a descargar contenido.
4. Obtener snapshot Oracle de solo lectura y reconciliarlo con el DDL publicado.
