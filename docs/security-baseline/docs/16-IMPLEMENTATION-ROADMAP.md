# Hoja de ruta incremental de adecuación

D199–D202. No es un calendario garantizado; prioridades por dependencia y riesgo. Primera entrega es inventario, no reescritura. Mantener documentación y observatorio en paralelo, sin alterar resultados anteriores.

| Fase | Trabajo | Salida / gate |
|---|---|---|
| 0 Inventario | Repo, stack efectivo, DB, roles, APIs, motor, OpenBao, DR, scripts, observatorio, gates y evidencia previa. | Inventario, brechas y trazabilidad inicial. |
| 1 Diseño de adecuación | Mapear permisos, DDL y estructura existente; identificar incompatibilidades; plan de respaldo y migración. | ADRs y migraciones revisadas, plan de pruebas. |
| 2 Identidad/RBAC | Asignaciones, ámbitos, catálogos, guardas de sesión. | G02, pruebas RBAC. |
| 3 Motor y administración | PDP/PEP/PIP/PAP, delegación, Maker-Checker, revisión, reserva granular. | G03, AUT/ADM/MOT. |
| 4 Datos | Migraciones aditivas, integridad, versionamiento, recursos y referencias. | BD/PER; respaldo compatible previo. |
| 5 Cifrado/búsqueda | Verificar Transit existente, AAD, DEK, HMAC, proyección, rotaciones y migración controlada. | G04/G06, BUS/CRI. |
| 6 Auditoría y DR | Persistencia, checkpoints, recuperación aislada y reconciliación. | G07/G09, DR. |
| 7 Integración y demo | E2E, seguridad, gates, observatorio, documentación y riesgos. | G01/G05/G08/G10, informe honesto. |

Las fases 2–5 deben organizarse en cortes verticales pequeños y consistentes; no habilitar un endpoint con datos reales antes de tener autorización, cifrado y auditoría requeridos. Dependencias de auditoría se implementan desde primeras operaciones, no se posponen al cierre. Backups antes de cambios de datos y claves. El observatorio refleja progreso real de cada fase.

## Primera entrega de Codex

Usar `PROMPT-CODEX.md`. Entregar inventario con rutas/símbolos y versiones efectivas, clasificación reutilizar/modificar/crear, brechas por decisión, matriz exacta actual vs esperada, plan SQL de cambios (no ejecutado), impacto en tests, mapeo de gates existentes, riesgos y bloqueos. No cambiar requisitos por conveniencia. Priorizar vertical slice y recuperación verificable de la PoC, no grandes volúmenes ni sustitución de tooling por estética.

## Definition of Done por cambio

Requisito/decisión identificados; implementación revisable; migración probada y recuperable si aplica; pruebas positivas, negativas y regresión ejecutadas; evidencia sanitizada con commit/entorno; riesgo residual documentado; observatorio y guía alineados. Bloqueos se informan, no se transforman en PASS. Para operación crítica, aprobación independiente exigida. Fecha de presentación de referencia 18-12-2026: no prometer finalización si inventario/evidencias no lo permiten.
