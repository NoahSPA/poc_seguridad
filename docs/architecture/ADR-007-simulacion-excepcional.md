# ADR-007 · Simulación y acceso excepcional

**Estado:** Aprobado · 16 de diciembre de 2026.

El perfil `SOPORTE` recibe por defecto una representación sintética fija. El modo excepcional usa el documento protegido sintético ya cifrado de la causa. La ruta excepcional revalida un grant vigente y la pertenencia al tribunal del soporte, del administrador otorgante y de la causa. La autorización de otorgamiento exige `ADMIN_PERMISOS` y un beneficiario `SOPORTE` distinto. El administrador puede conceder y revocar, mientras su perfil por sí solo carece de lectura.

El grant excepcional exige motivo, ticket y un TTL de 1 a 30 minutos. Su tipo se fija en servidor según la ruta. Solo lo consume la operación de simulación excepcional. El alta y la revocación del otorgante comparten transacción con su evento. La entrega autentica el documento y confirma `SIMULATION_ACCESS` antes de responder. La vigencia utiliza el reloj UTC y termina en el instante de expiración. Las solicitudes posteriores a una revocación confirmada vuelven a comprobar el permiso. Se conserva la semántica de solicitudes en curso del [ADR-006](ADR-006-delegaciones-temporales.md).

La prueba es local y utiliza identidades y contenido sintéticos. La simulación se limita al catálogo de la PoC. La prueba de posesión para un entorno compartido sigue en DA-06.
