# Catálogo de pruebas negativas de autorización

**Estado:** ejecutada contra Docker/Oracle el 2026-12-17T14:27:05Z. 81 filas, 0 respuestas con contenido en una denegación. El alta de grant respondió `503` vacío, así que la expiración y la revocación de un grant vigente no quedaron demostradas.

**Estado:** la matriz se repitió el 2026-12-17T15:14:01Z. 81 filas, 0 fallos de la matriz y cuerpo vacío en las denegaciones. `grant-alta` volvió a responder `503`. No se crearon las filas de expiración ni de revocación. Siguen **BLOQUEADAS**.

La expiración y la revocación posteriores a un alta de grant exitosa siguen **BLOQUEADAS**.

Este catálogo enlaza escenarios negativos que ya existen en el código. La
presencia del método no implica que la ejecución actual esté aprobada. El
resultado válido debe venir de Surefire con fecha, entorno y revisión.

| Control/área | Prueba existente | Cobertura negativa |
|---|---|---|
| Sesión/CSRF | `ModeloCasosTest.mutacionSinCsrfQuedaDenegada` | mutación sin CSRF y logout sin protección |
| Sesión/rol vigente | `ModeloCasosTest.rolCerradoNiegaLaSiguienteLlamadaYElLogoutInvalida` | cambio de rol aplicado en la siguiente llamada |
| Causa/tribunal | `ModeloCasosTest.accesoPorTribunalYModificacion` | actor fuera de tribunal y permiso insuficiente |
| Documentos | `ModeloCasosTest.documentoCifradoYSuModificacion` | descarga/modificación sin permiso |
| Reserva/grants | `ModeloCasosTest.reservaAutorizacionYSimulacion` | lectura cruzada, reglas y DENY vigente |
| Administración | `ModeloCasosTest.asignarRolPermisoYModificarAsignacionYBorrador` | rol/permiso/política sin autoridad |
| Roles | `ModeloCasosTest.crearRolConPermisosMarcados` | administrador incorrecto, duplicado y exportación prohibida |
| Usuarios | `ModeloCasosTest.altaYBajaDeUsuario` | alta/baja sin autoridad y auto-baja |
| Auditoría | `ModeloCasosTest.pesquisaSoloDelAuditor` | pesquisa por actor no auditor |
| CSRF/TLS/sesión | `PublicCaseIntegrationTest.requiresCsrfForLoginAndLogout` | mutaciones sin CSRF |
| Identidad servidor | `PublicCaseIntegrationTest.sec016IgnoresClientSuppliedIdentityRoleAndCourt` | ignora identidad, rol y tribunal enviados por cliente |
| Reserva por tribunal | `PublicCaseIntegrationTest.sec003DeniesSameCourtWithoutRequiredRoleAndConcealsAbsence` | rol insuficiente y ocultación de ausencia |
| Reserva cruzada | `PublicCaseIntegrationTest.sec005DeniesReadersInAnotherCourt` | tribunal distinto |
| Revocación de rol | `PublicCaseIntegrationTest.sec029ReevaluatesRoleChangeOnTheSameSession` | reevaluación sin cerrar la sesión |
| Administración | `PublicCaseIntegrationTest.sec030DeniesAdminRoleWithoutReservedReadPermission` | rol administrativo no equivale a lectura reservada |
| Rutas no catalogadas | `PublicCaseIntegrationTest.deniesUnlistedEndpoints` | deny default |
| Datos públicos | `PublicCaseIntegrationTest.rejectsMissingOrInvalidRitWithoutReturningData` | RIT inválido sin filtración |
| Fallo de política | `PublicCaseIntegrationTest.restrictedLookupFailsClosedIfPolicyDataIsUnavailable` | indisponibilidad devuelve denegación segura |

## Brechas de ejecución

- No hay una ejecución parametrizada única que recorra todas las filas de la
  matriz de endpoints.
- La suite `ModeloCasosTest` y la integración Oracle requieren JDK y conexión
  al Oracle aislado. Este entorno no los tiene disponibles.
- No se modifica ninguna expectativa para forzar resultados verdes.
- La aceptación humana de la cobertura y la correspondencia método-endpoint
  permanece pendiente.
