# Administración, delegación y separación de funciones

D110–D120. Autoridad administrativa y lectura son independientes. Un administrador de tribunal puede otorgar acceso a información que no está autorizado a leer, pero solo dentro de su delegación. La administración del sistema no es autoridad judicial. Las operaciones de configuración requieren permiso funcional de la matriz, ámbito y delegación válida; ninguna autoridad supera DENY aplicable a la operación.

## Delegación

Persistir asignación de rol autorizante, ámbito (global/competencia/tribunal), destinatarios, acciones delegables, tipos de recursos, sensibilidad, límites de vigencia, asignador, estado e historial. Permisos funcionales y autoridad de delegación se validan conjuntamente. Los destinatarios colectivos se resuelven dinámicamente; controlar incorporación a grupos, roles y tribunales como potencial concesión indirecta. Autorizaciones a otros tribunales requieren facultad específica. No deducir autoridad de lectura ni delegación por el nombre de rol. Validar que beneficiarios y contexto sean compatibles; una autorización no suple permiso funcional.

## Operaciones críticas

| Operación | Control |
|---|---|
| Autorizar a otro usuario dentro del ámbito, revocar ALLOW ordinario | Directo bajo delegación, política y auditoría |
| Aplicar DENY individual o levantar reserva ordinaria | Directo salvo beneficio propio, sensibilidad u otra condición crítica |
| Asignar rol judicial; modificar permisos de rol | Doble control |
| Otorgar alcance global; publicar política transversal | Doble control |
| Autoasignarse rol, autorizarse, modificar rol propio, incorporarse a grupo autorizado o levantar reserva en beneficio propio | Doble control |
| Levantar reserva altamente sensible, exportar masivamente, cambiar autoridad de delegación | Doble control |
| Fuera de ámbito, superar delegación, eliminar evidencia ordinariamente | Denegar |

La clasificación de exportación masiva y sensibilidades es configuración controlada; no inventar umbral. Mientras no exista definición operativa, tratar exportación de múltiples causas como crítica conservadoramente y elevar el mapeo. Un cambio indirecto se evalúa por su impacto efectivo, no solo por su nombre.

## Maker-Checker

```mermaid
stateDiagram-v2
    [*] --> BORRADOR
    BORRADOR --> PENDIENTE_APROBACION: validar y simular
    PENDIENTE_APROBACION --> APROBADA: otra identidad autorizada
    PENDIENTE_APROBACION --> RECHAZADA
    APROBADA --> EJECUTADA: revalidar y aplicar
    APROBADA --> INVALIDADA: cambio de payload / autoridad / vigencia
```

Vincular aprobación al identificador, versión, hash canónico del contenido y ámbito exactos. El solicitante no puede aprobar su solicitud ni usar otro rol/sesión para hacerlo; evitar que el aprobador se beneficie por la misma operación sin control independiente. Verificar autoridad de ambos, reglas vigentes, expiración, integridad y estado al ejecutar. Ejecución idempotente, una sola aplicación transaccional, evitar duplicidad y TOCTOU con control de revisión/bloqueo. Registrar solicitudes, aprobaciones, rechazos, invalidaciones y resultado. Si no hay una autoridad independiente con capacidad aprobada, bloquear: no inventar permiso nuevo ni darlo automáticamente.

## Publicación de políticas

BORRADOR → VALIDADA (estructura, alcance, condiciones, simulación) → PENDIENTE_APROBACION → APROBADA → PUBLICADA → RETIRADA/SUSTITUIDA. Publicación de versión exacta e inmutable, nueva versión para cambios. Solo versiones activas, vigentes y aplicables participan. Retiro no borra historial. Simulación protegida, sin revelar datos judiciales ni conteos no autorizados. Revocar ALLOW elimina esa vía, no otras; levantar DENY no concede ALLOW.

## Acceso excepcional

Break Glass de la PoC es un ALLOW temporal, específico, justificado, con aprobación independiente y notificación a seguridad. No bypass de DENY, roles, cifrado o auditoría. Si existe reserva aplicable debe levantarse por el procedimiento correspondiente. Representar mediante solicitud y regla temporal; no duplicar motor. Expiración sin dependencia de job.

## Persistencia y pruebas

AUTORIDAD_DELEGACION, DELEGACION_PERMISO, SOLICITUD_SEGURIDAD, SOLICITUD_APROBACION, POLITICA_APROBACION (candidatas). Solicitud/aprobación y sus hashes protegidos; política versionada. `ADM-01–14`, `E2E-06/07/08/21`; probar también cambios de grupos y roles que beneficien indirectamente, aprobación propia y replay de solicitudes. Ver catálogo.
