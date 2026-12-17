# Matriz de autorización de endpoints

El verificador de contrato lee la columna de permiso desde [`../api/endpoints.approved.json`](../api/endpoints.approved.json) y exige que cada fila administrativa apunte a esta matriz. Esta tabla sigue siendo la revisión humana de la acción y del PEP. No sustituye la ejecución de las pruebas.

**Estado:** En progreso · 17 de diciembre de 2026  
**Alcance:** backend Spring Boot de la PoC, datos sintéticos y Oracle aislado.

La autenticación HTTP es solo el primer filtro. Cada fila sensible debe tener
un PEP que reevalúe sujeto, acción, recurso y contexto en la solicitud. Una
respuesta `200` o `2xx` solo es evidencia si existe una prueba positiva; una
denegación debe tener prueba negativa o quedar `PENDIENTE`.

El inventario de pruebas negativas existentes está en
[`NEGATIVE-TEST-CATALOG.md`](NEGATIVE-TEST-CATALOG.md). Su presencia no
equivale a ejecución aprobada.

| Método y ruta | Acción | PEP/servicio que decide | Denegación esperada |
|---|---|---|---|
| `GET /api/v1/modelo/permisos` | consultar permisos propios | `ModeloServicio.permisos` | `403` |
| `GET /api/v1/modelo/causas/{rit}` | visualizar causa | `ModeloServicio.consultar` | `403`/`404` según búsqueda permitida |
| `GET /api/v1/modelo/causas` | listar causas | `ModeloServicio.listar` | `403` |
| `POST /api/v1/modelo/causas` | crear causa | `ModeloServicio.crearCausa` | `403` |
| `POST /api/v1/modelo/documentos` | crear documento | `ModeloServicio.crearDocumento` | `403` |
| `GET /api/v1/modelo/documentos` | listar documentos | `ModeloServicio.listarDocumentos` | `403` |
| `GET /api/v1/modelo/documentos/{id}/contenido` | descargar contenido | `ModeloServicio.descargar` + auditoría durable | `403`/`503`, sin contenido |
| `POST /api/v1/modelo/reservas` | reservar causa | `ModeloServicio.reservar` | `403` |
| `POST /api/v1/modelo/autorizaciones` | crear grant | `ModeloServicio.autorizar` | `403` |
| `POST /api/v1/delegaciones` | delegar lectura reservada | `DelegationService` + PEP reservado | `403` |
| `GET /api/v1/causas/reservadas/{rit}` | leer causa reservada | `ReservedCaseAuthorization` | `403`, sin confirmación |
| `GET /api/v1/auditoria/eventos` | pesquisar auditoría | `AuditSearchController` | `403` |
| `POST /api/v1/modelo/usuarios` | administrar usuarios | `ModeloServicio.crearUsuario` | `403` |
| `POST /api/v1/modelo/roles` | administrar roles | `ModeloServicio.asignarRol` | `403` |
| `POST /api/v1/modelo/permisos` | asignar permisos | `ModeloServicio.asignarPermiso` | `403` |
| `GET /api/v1/causas/publicas` | consultar causa pública | `ConsultarCausaPublica` | `404`/respuesta pública |
| `POST /api/v1/causas/publicas` | registrar causa pública | `CaseRegistrationController` + servicio | `401`/`403` |
| `POST /api/v1/causas/reservadas` | registrar causa reservada | `CaseRegistrationController` + servicio | `401`/`403` |
| `POST /api/v1/posesion/desafio` | emitir desafío acotado | `DevicePossession` + sesión autenticada | `401`/`403` |
| `GET /api/v1/causas/reservadas` | leer causa reservada | `ReservedCaseAuthorization` | `403`, sin confirmación |
| `GET /api/v1/causas/reservadas/contenido/verificacion` | verificar documento | `ReservedDocumentVerification` + PEP reservado | `403`/`503` |
| `GET /api/v1/causas/reservadas/contenido` | entregar documento | `DevicePossession` + `ReservedDocumentStore` + auditoría | `403`/`503`, sin contenido |
| `GET /api/v1/simulacion` | simular política | `ReservedCaseAuthorization.canSimulate` | `403` |
| `GET /api/v1/simulacion/excepcional/contenido` | acceso excepcional | PEP reservado + grant temporal + posesión | `403`/`503`, sin contenido |
| `POST /api/v1/delegaciones` | crear delegación | `DelegationService` + PEP reservado | `403` |
| `POST /api/v1/simulacion/grants` | crear grant excepcional | `DelegationService` + PEP reservado | `403` |
| `POST /api/v1/delegaciones/{id}/revocacion` | revocar delegación | `DelegationService` + auditoría | `403` |
| `GET /api/v1/causas/reservadas/version-documental` | leer Transit | `TransitDocumentController` + PEP + auditoría | `403`/`503`, sin bytes |
| `POST /api/v1/causas/reservadas/version-documental` | escribir Transit | `TransitDocumentController` + PEP + propiedad | `403`/`409` |
| `GET /api/v1/perfil` | consultar perfil | `ConsultarPerfil` | `401`/`403` |
| `GET /api/v1/sesion` | consultar sesión | `SessionController` | `401` |
| `POST /api/v1/sesion/revocacion` | revocar sesión | `RevocarSesion` | `401`/`403` |

## Criterios de revisión

La lista formal de aceptación está en
[`AUTHORIZATION-HUMAN-ACCEPTANCE.md`](AUTHORIZATION-HUMAN-ACCEPTANCE.md).

- `SecurityConfiguration` mantiene `denyAll` por defecto; `authenticated()` no
  se considera autorización de negocio.
- La decisión debe usar estado actual de Oracle en cada solicitud; no se
  aceptan roles, tribunales ni clasificación provenientes del cuerpo HTTP.
- Las rutas de contenido deben probar que una denegación no entrega bytes y
  que una falla de auditoría responde `503` antes del descifrado.
- El catálogo se debe actualizar junto con cada endpoint nuevo. La validación
  humana debe revisar que la acción y el recurso correspondan al caso de uso.

El permiso base de los endpoints del modelo general se aplica mediante
`ModeloServicio.tienePermiso(s)`, que vuelve a partir de la identidad vigente
por solicitud. Esta centralización no reemplaza las comprobaciones posteriores
de tribunal, clasificación, DENY, propiedad del documento ni alcance del
recurso; esas decisiones permanecen en el servicio para evitar confundir PEP
con autorización de objeto.

## Estado y límite DBA

La cuenta de aplicación y la retención/privilegios DBA no son administrables
por el área de desarrollo en esta PoC. Oracle aislado está disponible para
pruebas E2E, pero la creación de usuarios, grants de DBA, políticas de
retención institucional y custodia fuera del proceso quedan `PENDIENTE`
/ fuera de alcance. No se simula ni se declara resuelto ese control.
