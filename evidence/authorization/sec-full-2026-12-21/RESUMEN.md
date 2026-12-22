# SEC 2026-12-21

Corrida contra el backend Docker `unijud-app` en `https://127.0.0.1:8443`, Oracle `UNIJUDPDB` y el árbol `a4ea243` con cambios locales. No hay revisión independiente.

| Control | Resultado | Hecho observado |
| --- | --- | --- |
| SEC-001 | VERIFICADO | Anónimo en el modelo: 401 vacío. |
| SEC-002 | VERIFICADO | Consulta autenticada de causa pública del modelo: 200. |
| SEC-003 | VERIFICADO | Tras exigir clasificación, `consulta-demo` recibe 403 vacío sobre C-310-2026. La causa pública sigue en 200 y el lector civil en 200. 2026-12-22T00:12Z. |
| SEC-004 | VERIFICADO | Lector civil sobre C-310-2026: 200. |
| SEC-005 | VERIFICADO | Lector laboral antes del grant: 403 vacío. |
| SEC-006 | VERIFICADO | Descarga sin permiso: 403 vacío. Descarga autorizada de un documento nuevo: 200 y el contenido coincide. Documentos viejos de C-310-2026 responden 503 por etiqueta GCM que esta KEK no abre. |
| SEC-007 | VERIFICADO | Consulta asignando rol: 403 vacío. |
| SEC-008 | VERIFICADO | Grant y acceso en la misma sesión: 204 y 200. |
| SEC-009 | VERIFICADO | Grant de un minuto; después de 65 s: 403 vacío. |
| SEC-010 | VERIFICADO | Revocación 204 y consulta siguiente 403 vacío. |
| SEC-011 | VERIFICADO | Auto-otorgamiento: 403 vacío. |
| SEC-012 | VERIFICADO | Consulta delegando: 403 vacío. |
| SEC-013 | VERIFICADO | Logout 204 y la llamada siguiente 401 vacío. |
| SEC-014 | VERIFICADO | Alta sin CSRF: 403 vacío. |
| SEC-015 | VERIFICADO | Alta con campo `tribunal` extra: 400. Alta sin ese campo: 201. 2026-12-22T00:12Z. |
| SEC-016 | VERIFICADO | Consulta no asigna rol: 403 vacío. |
| SEC-017 | VERIFICADO | `UNIJUD_RUNTIME` lee el blob: 73 bytes y el marcador en claro no aparece. 2026-12-22T00:24Z. |
| SEC-018 | VERIFICADO | Un byte alterado del blob responde 503 vacío. Tras restaurar el byte, la descarga autorizada vuelve a 200. |
| SEC-019 | VERIFICADO | Con `/tmp/unijud-tls/kek-unavailable`, la descarga autorizada responde 503 vacío. El blob sigue en 73 bytes y el claro no aparece. Al retirar el archivo, la descarga responde 200. 2026-12-22T01:22Z. |
| SEC-020 | VERIFICADO | Simulación sin permiso: 403 vacío. |
| SEC-021 | VERIFICADO | Simulación con permiso: 200. |
| SEC-022 | VERIFICADO | Consulta en pesquisa, con Fetch Metadata: 403 vacío. |
| SEC-023 | VERIFICADO | Auditor con Fetch Metadata: 200, 2021 bytes. Sin esas cabeceras: 403 vacío. |
| SEC-024 | VERIFICADO | Con la bitácora forzada a fallar, la descarga responde 503 vacío. Al retirar el fallo, responde 200. 2026-12-22T00:26Z. |
| SEC-025 | VERIFICADO | 20 login fallidos 401 vacíos, el 21.º 429 vacío y, tras 61 s, login válido 204. |
| SEC-026 | VERIFICADO | Revisión estática del frontend: 57 archivos, PASS. |
| SEC-027 | VERIFICADO | Con clave pública efímera de 60 caracteres, el desafío responde 200. Sin firma: 403. Con firma: 200. La misma firma: 403. La clave privada no se conservó y el contenedor volvió sin esa variable. 2026-12-22T01:23Z. |
| SEC-028 | VERIFICADO | Ruta no catalogada con sesión: 403 vacío. |
| SEC-029 | VERIFICADO | Cierre de rol con sesión activa: 200, cierre 204, siguiente llamada 403, rol restaurado 204. |
| SEC-030 | VERIFICADO | Administrador descargando documento: 403 vacío. |
| SEC-031 | VERIFICADO | Dos revocaciones concurrentes: 204 y 409. La consulta siguiente: 403 vacío. |
| SEC-032 | VERIFICADO | `UNIJUD_APP` recibe ORA-20003 en UPDATE y DELETE. `AUDIT_WRITER` sigue en ORA-01031. El dueño de la tabla puede desactivar el trigger. 2026-12-22T00:12Z. |
| SEC-033 | VERIFICADO | `EnvelopeRotationTest` reenvuelve con dos KEK aleatorias en memoria: el nonce y el ciphertext no cambian y solo la KEK nueva abre el sobre. No tocó el PDB. 2026-12-22T01:20Z. |
| SEC-034 | VERIFICADO | Reinicio inmediato: sesión previa 401, grant vigente 200 y bitácora de 3497 a 3500. El 403 anterior correspondía a un grant ya vencido. 2026-12-22T00:25Z. |
| SEC-035 | VERIFICADO | La misma sesión lee la causa en 200, responde 503 vacío mientras existe `/tmp/unijud-tls/permissions-down` y vuelve a 200 al retirar el archivo. 2026-12-22T01:22Z. |
| SEC-036 | VERIFICADO | Alta del modelo: 201, RIT repetido 409, consulta 403. |
| SEC-037 | VERIFICADO | Reserva por tribunal: 200. Consulta reservando: 403. |

Surefire del árbol: 73 pruebas, 0 fallos, 0 errores, 1 omitida. `ModeloCasosTest`: 15/15. El contrato OpenAPI de la corrida previa reportó 35/35. La matriz negativa histórica sigue con rutas retiradas en 404. La revisión humana independiente no se hizo.
