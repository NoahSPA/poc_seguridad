# Matriz E2E exhaustiva de eventos de auditoría

Fecha del corte: 2026-12-18. Entorno: Docker Desktop, Oracle 19c aislado, esquema `UNIJUD_APP`.

Regla: `VERIFICADO` exige flujo positivo, flujo negativo y consulta directa de `auditoria_seguridad`. La existencia de un valor en el enum o en un documento no constituye evidencia.

| Evento | Positivo | Negativo | Persistencia directa | Estado | Evidencia/prueba |
|---|---|---|---|---|---|
| `ACCESS_DENIED` | Sí | Sí, anónimo y autenticado | Sí | VERIFICADO | `ModeloCasosTest.denegacionAnonimaQuedaEnLaBitacora` |
| `AUDIT_QUERY_EXECUTED` | Sí | Sí | Sí, vía pesquisa | VERIFICADO | `ModeloCasosTest.pesquisaSoloDelAuditor` |
| `GRANT_CREATED` | Sí | Sí | Sí | VERIFICADO | `ModeloCasosTest.reservaAutorizacionYSimulacion`, rollback forzado |
| `GRANT_REVOKED` | Sí | conflicto/denegación | Sí | VERIFICADO | `ModeloCasosTest.reservaAutorizacionYSimulacion` |
| `RESERVED_CONTENT_ACCESS` | Sí | Sí | Sí | VERIFICADO | `ModeloCasosTest.documentoCifradoYSuModificacion` |
| `SIMULATION_ACCESS` | Sí | Sí | Sí | VERIFICADO | `ModeloCasosTest.reservaAutorizacionYSimulacion` |
| `MODEL_CAUSA_CONSULTADA` | Sí | Sí | Sí | VERIFICADO | `auditoriaPersistidaIncluyeOperacionYContexto` |
| `MODEL_CAUSA_LISTADA` | Sí | Sí | Sí | VERIFICADO | suite Oracle |
| `MODEL_CAUSA_CREADA` | Sí | Sí | Sí | VERIFICADO | `puenteYConsultaDelModelo` |
| `MODEL_CAUSA_MODIFICADA` | Sí | Sí | Sí | VERIFICADO | `accesoPorTribunalYModificacion` |
| `MODEL_DOCUMENTO_CREADO` | Sí | autorización | Sí | VERIFICADO | `documentoCifradoYSuModificacion` |
| `MODEL_DOCUMENTO_LISTADO` | Sí | autorización | Sí | VERIFICADO | `documentoCifradoYSuModificacion` |
| `MODEL_DOCUMENTO_MODIFICADO` | Sí | Sí | Sí | VERIFICADO | `documentoCifradoYSuModificacion` |
| `MODEL_RESERVA_CREADA` | Sí | Sí | Sí | VERIFICADO | `reservaAutorizacionYSimulacion` |
| `MODEL_RESERVA_LEVANTADA` | Sí | Sí | Sí | VERIFICADO | `reservaAutorizacionYSimulacion` |
| `MODEL_USUARIO_CREADO` | Sí | Sí | Sí | VERIFICADO | `altaYBajaDeUsuario` |
| `MODEL_USUARIO_CERRADO` | Sí | Sí | Sí | VERIFICADO | `altaYBajaDeUsuario` |
| `MODEL_ROL_ASIGNADO` | Sí | Sí | Sí | VERIFICADO | `asignarRolPermisoYModificarAsignacionYBorrador` |
| `MODEL_ROL_CERRADO` | Sí | Sí | Sí | VERIFICADO | `asignarRolPermisoYModificarAsignacionYBorrador` |
| `MODEL_ROL_CREADO` | Sí | Sí | Sí | VERIFICADO | `crearRolConPermisosMarcados` |
| `MODEL_PERMISO_ASIGNADO` | Sí | Sí | Sí | VERIFICADO | `asignarRolPermisoYModificarAsignacionYBorrador` |
| `MODEL_POLITICA_MODIFICADA` | Sí | Sí | Sí | VERIFICADO | `asignarRolPermisoYModificarAsignacionYBorrador` |
| `MODEL_REGLAS_CONSULTADAS` | Sí | Sí | Sí | VERIFICADO | `reservaAutorizacionYSimulacion` |
| `MODEL_SESION_REVOCADA` | Sí | Sí | Pendiente de consulta directa | PARCIAL | `rolCerradoNiegaLaSiguienteLlamadaYElLogoutInvalida` |
| `RESERVED_CONTENT_WRITE` | No existe flujo vigente | No | No | NO APLICABLE | No se usa en el modelo actual |
| `EXCEPTIONAL_ACCESS_GRANTED` | No existe ruta vigente | No | No | PENDIENTE | Requiere flujo excepcional vigente |
| `PUBLIC_CASE_CREATED` | Fixture histórico | Fixture histórico | No aislada en esta matriz | PARCIAL | Evidencia histórica fuera del modelo vigente |
| `RESERVED_CASE_CREATED` | Fixture histórico | Fixture histórico | No aislada en esta matriz | PARCIAL | Evidencia histórica fuera del modelo vigente |

## Resultado

La suite Oracle ejecutada sobre el corte actual reportó 71 tests, 0 fallos, 0 errores y 1 omitido. La matriz no convierte automáticamente todos los eventos en cumplimiento: los eventos parciales y pendientes mantienen ese estado.

## Aprobación humana independiente

Pendiente. Debe revisar esta matriz una persona distinta de quien implementó los controles, confirmar las evidencias y registrar nombre, fecha, alcance y decisión.

```text
Revisor independiente: ____________________
Fecha UTC: _________________________________
Decisión: APROBADO / APROBADO CON RESIDUALES / RECHAZADO
Observaciones: _____________________________
```
