# ADR-005 · Auditoría durable y pesquisa de la PoC

**Estado:** Aprobado · 16 de diciembre de 2026.

Decisión aplicada en la PoC sintética del 10 de diciembre de 2026.

La bitácora durable usa Oracle aislado, separado del esquema judicial lógico mediante credenciales y permisos definidos por el DBA. El área de desarrollo no administra usuarios, grants de DBA, retención institucional ni custodia fuera del proceso; esos puntos quedan documentados como fuera de alcance de esta PoC y pendientes de aceptación del equipo responsable. La prueba de desarrollo verifica persistencia, separación lógica y fallo seguro, pero no inventa evidencia de privilegios que el equipo no puede otorgar.

La entrega tiene tres requisitos consecutivos y excluyentes: sesión y autorización por rol/tribunal, descifrado GCM autenticado, y confirmación de una fila durable de auditoría. El servicio recibe bytes del descifrado y solo los entrega al controlador si la inserción se confirma. Si falla la inserción, descarta el búfer y devuelve `503` vacío. La ruta de verificación de UC-03 permanece separada y responde con estado, mientras la ruta de entrega envía un adjunto sin caché.

La pesquisa reevalúa la pertenencia al perfil auditor en la BD judicial antes de usar la credencial lectora. Los filtros son parámetros enlazados y los resultados se ordenan por fecha e ID con límites de 100 filas por respuesta y 10 000 filas de desplazamiento. Se confirma un segundo evento de auditoría al completar la consulta y antes de responder con los resultados. Una indisponibilidad de lectura o escritura deja la respuesta sin datos.

La separación no constituye un almacén externo resistente a un administrador de la BD o al host. El proyecto debe acordar custodia, retención y análisis fuera del proceso para un entorno compartido. [Catálogo](../security/AUDIT-EVENT-CATALOG.md) · [Operación](../operations/AUDITORIA-LOCAL.md)
