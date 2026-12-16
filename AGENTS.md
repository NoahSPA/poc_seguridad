# AGENTS.md — UNIJUD Security Reference Architecture

## Misión
Construir una PoC Angular 22+ / Spring Boot 4 cuya seguridad pueda demostrarse, medirse, explicarse y mantenerse. Plazo: viernes 18 de diciembre de 2026. Priorizar profundidad de controles, evidencia y simplicidad sobre volumen de datos o cantidad de componentes.

## Fuentes de verdad
- `docs/BASES-CONCURSO.md`: requisitos del concurso (prevalecen sobre propuestas).
- `docs/IMPLEMENTATION-PLAN.md`: plan vivo, decisiones propuestas y criterios de aceptación.
- `SECURITY.md`: restricciones permanentes.
Si existen documentos previos del repositorio, reconciliarlos sin sobrescribir instrucciones vigentes. Registrar conflictos y decisiones en ADR.

## Forma de trabajo
1. Inspeccionar repositorio, instrucciones locales, versiones, arquetipos, herramientas, estado Git y restricciones antes de editar.
2. Mantener el plan vivo con progreso, decisiones, descubrimientos, bloqueos y resultados verificables. No confundir propuestas con decisiones aprobadas.
3. Implementar cortes verticales pequeños. Para cada control: diseño, código, pruebas positivas/negativas, ejecución real, evidencia y documentación.
4. Usar componentes estándar y dependencias justificadas. No implementar primitivas criptográficas ni mecanismos de sesión propios. La PoC compila con Java 25 y ordena el monolito en `features` y `shareds`. El arquetipo institucional es referencia de carpetas: no adoptar `unijud-lib-common`, Spring Boot 4.1, módulos Maven `client`/`application`, RabbitMQ, ShedLock, Native Federation ni paquetes `@unijud/*`. [ADR-015](docs/architecture/ADR-015-cortes-verticales.md).
5. Trabajar exclusivamente con datos sintéticos, infraestructura aislada y recursos autorizados. No acceder a producción, legacy ni credenciales reales. No ejecutar operaciones destructivas fuera del sandbox de PoC.
6. No debilitar controles ni omitir pruebas para obtener resultados verdes. No inventar reportes, métricas, cumplimiento normativo ni resultados.
7. Mantener cambios acotados; no revertir cambios ajenos ni crear commits/push sin autorización explícita.
8. Cuando exista un bloqueo, registrar causa, impacto, alternativa y estado. No confundir mocks con evidencia E2E.
9. Antes del cierre, realizar revisión independiente si hay capacidad disponible; de lo contrario indicar que falta independencia. La aceptación corresponde al equipo humano.

## Definition of Done
Build reproducible; código y políticas revisables; pruebas ejecutadas y aprobadas; matriz de trazabilidad actualizada; evidencia con comando, fecha UTC, entorno, versión y commit o hash del estado evaluado; riesgos residuales; documentación de operación suficiente para otro integrante.

Estados: PENDIENTE, EN PROGRESO, IMPLEMENTADO, VERIFICADO, BLOQUEADO, NO APLICABLE. IMPLEMENTADO no equivale a VERIFICADO.

## Primera tarea
Inspeccionar y entregar `docs/discovery/PROJECT-ASSESSMENT.md`, inventario de dependencias y plan adaptado al repositorio. Identificar diferencias respecto del plan y priorizar UC-01 a UC-07. No declarar cumplimiento ni resultados sin ejecución. No iniciar cambios de infraestructura externa. Si el repositorio está vacío, proponer estructura mínima y documentar esa condición.

## Skills de proyecto
Usa `$unijud-orchestrator` para coordinar el trabajo y los skills especializados en `.agents/skills/` según la tarea. Consulta README-SKILLS.md. Los skills no reemplazan las bases ni la política de seguridad.

## Gobierno del modelo de datos
Toda modificación que afecte el modelo de datos, persistencia, restricciones, relaciones, migraciones o seguridad de la información deberá utilizar el skill `database-model-governance`.

Una modificación del modelo no se considerará finalizada mientras sus artefactos derivados, documentación, datos sintéticos, pruebas y Observatorio permanezcan desactualizados.

No está permitido omitir verificaciones, modificar artificialmente indicadores ni declarar sincronización sin evidencias.

Los cambios que no puedan verificarse deberán quedar explícitamente registrados como bloqueados o pendientes.
