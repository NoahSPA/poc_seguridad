# Verificación de navegador — lector-civil

## Identidad y alcance

- Fecha UTC: 2026-12-17T23:21:57Z
- Usuario: `lector-civil`
- Rol observado: `JUEZ`
- Tribunal: `CIVIL-01`
- Commit de referencia: `c4ebf8b` (estado de trabajo con cambios locales)
- Entorno: frontend Docker en `http://localhost:4200`

## Permisos observados en la cuenta

La pantalla de cuenta mostró como vigentes, con alcance `CIVIL-01`: búsqueda/listado/visualización de causas, modificación y asociación de personas, historial y rectificación de personas, consulta de reglas, creación/modificación/listado/visualización/descarga de documentos y búsquedas/visualización de personas.

## Casos ejecutados en navegador

| Caso | Entrada | Resultado observado | Estado |
|---|---|---|---|
| Inicio de sesión | `lector-civil` | Sesión activa; `JUEZ · CIVIL-01` visible | VERIFICADO |
| Consulta pública | `C-100-2026` | HTTP 200; tribunal, estado y procedimiento visibles; sin carátula | VERIFICADO |
| Lista de documentos, causa inexistente | `C-100-2026` | HTTP 404; mensaje “No hay una causa para ese RIT” | VERIFICADO como rechazo seguro |
| Lista de documentos, causa reservada | `C-310-2026` | HTTP 200; “La causa no tiene documentos” | VERIFICADO |
| Descarga de documento | sin identificador disponible | No se pudo ejecutar una descarga positiva porque `C-310-2026` no expone documentos | NO EVALUADO |

## Conclusión

La autenticación, el contexto de tribunal, la consulta pública y la respuesta segura ante causa inexistente quedaron comprobados en navegador. La capacidad declarada de descarga no queda completamente demostrada por esta sesión: falta sembrar o disponer de un `documento_version` sintético autorizado y repetir la descarga, además de su caso negativo con un usuario sin `DOCUMENTO_DESCARGAR`.

La matriz automatizada global de autorización permanece como evidencia complementaria en `evidence/authorization/negative-matrix/resultado.json`; no sustituye la evidencia visual de este usuario.

## Repetición

1. Iniciar sesión como `lector-civil`.
2. Confirmar rol y tribunal en Inicio.
3. Repetir consulta `C-100-2026`.
4. Repetir lista con `C-100-2026` y `C-310-2026`.
5. Cuando exista un identificador de documento sintético, ejecutar descarga y registrar HTTP, contenido entregado y auditoría.
