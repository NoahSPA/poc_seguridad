# Aceptación humana de autorización

**Estado:** PENDIENTE · no sustituye pruebas ni revisión del equipo.

La aceptación debe ser realizada por una persona distinta de quien implementó
el cambio, con el commit y los reportes de la ejecución disponibles.

## Lista de comprobación

- [ ] Revisar la matriz completa de endpoints y confirmar que cada acción y recurso corresponden al caso de uso.
- [ ] Confirmar que `SecurityConfiguration` mantiene `denyAll` por defecto y que `authenticated()` no sustituye al PEP de negocio.
- [ ] Revisar el contrato `AuthorizationPep`: sujeto, acción, recurso, contexto, razón, versión de política y `decisionId`.
- [ ] Confirmar que cada decisión usa el estado vigente de Oracle por solicitud y que los cambios de rol, grant o revocación se reflejan en la siguiente llamada.
- [ ] Ejecutar y revisar las pruebas negativas del catálogo, incluyendo que las denegaciones de contenido no entregan bytes.
- [ ] Ejecutar Oracle E2E con datos sintéticos y conservar comando, fecha UTC, entorno, versión y commit.
- [ ] Revisar auditoría durable antes de la entrega y el fallo de escritura (`503`, sin descifrado ni contenido).
- [ ] Revisar política de retención, separación de cuentas y custodia.
- [ ] Registrar que cuentas DBA, grants de DBA, retención institucional y custodia externa están fuera del alcance del área de desarrollo; el equipo responsable debe aceptarlo.
- [ ] Firmar el resultado: aprobado, aprobado con riesgos residuales o rechazado, con observaciones.

## Criterio de cierre

La autorización no se considera 7/7 mientras falte una ejecución E2E real,
la revisión independiente o la firma humana. El Observatorio debe reflejar el
estado resultante, sin editar indicadores para hacerla pasar.
