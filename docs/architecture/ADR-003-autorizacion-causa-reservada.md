# ADR-003 · Autorización de causas reservadas y sensibles

Decisión aplicada al corte UC-02 de la PoC del 10 de diciembre de 2026. Los roles y tribunales corresponden a fixtures sintéticos. La aceptación de la política para un despliegue institucional corresponde al equipo responsable del dato.

## Política

Spring Security exige una sesión válida en la ruta de causas reservadas. El controlador valida el RIT y consulta al componente de autorización con el sujeto del contexto de Spring, la acción `READ_RESTRICTED_CASE` y el RIT normalizado como referencia de recurso. La consulta a H2 obtiene en una sola sentencia el rol y tribunal actuales del sujeto y el tribunal y clasificación de la causa. La solicitud se permite únicamente con `LECTOR_RESERVADO` y el mismo tribunal, para causas `RESERVADA` o `SENSIBLE`. La función de administración de permisos carece de atribución de lectura. El servidor vuelve a consultar la política en cada solicitud.

El resultado interno incluye `allowed`, `reasonCode`, `policyVersion` y `decisionId`. La aplicación devuelve `403` vacío tanto para ausencia de permiso como para un RIT válido fuera del catálogo restringido. Un fallo del repositorio devuelve `503` vacío. El `200` contiene únicamente la confirmación `{"resultado":"AUTORIZADO"}`. La respuesta se marca con `Cache-Control: no-store`. [Inventario HTTP](../api/INVENTARIO.md)

## Alcance

La migración conserva los atributos de decisión de dos causas sintéticas. Si conviven una clasificación restringida y una proyección pública del mismo RIT, la ruta pública devuelve `404`. El modelo de fixtures usa un RIT único para identificar cada causa. El identificador definitivo debe validarse con el equipo antes de integrar otros catálogos.

La confirmación permite probar el acceso por objeto y tribunal. La apertura de documentos o entrega de campos reservados depende de los controles de cifrado y auditoría durable de B04 y B05. Las reglas de grants y de revocación para solicitudes en curso permanecen en DA-05. El cambio de rol confirmado se aplica a la siguiente solicitud, incluso con la sesión de origen activa. [Decisiones abiertas](ARCHITECTURE.md)
