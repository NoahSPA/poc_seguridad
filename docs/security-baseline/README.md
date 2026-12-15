# UNIJUD | Paquete maestro de seguridad para Codex

**Versión 1.0 conceptual — 15 de diciembre de 2026**

Los seis bloques del diseño están aprobados. Este paquete es la línea base de arquitectura para adecuar la PoC existente (Angular 22+, Spring Boot 4, Oracle 19c, OpenBao Transit). No es un informe de implementación, una certificación ni una evidencia de pruebas ejecutadas.

## Inicio rápido

1. Descomprimir en un directorio temporal, revisar `AGENTS.md` y `docs/00-MASTER-PLAN.md`.
2. En el repositorio real, integrar el AGENTS existente sin sobrescribir instrucciones previas y copiar los documentos a una ruta de diseño versionada (por ejemplo, `docs/security-baseline/`). Si ya hay archivos con esos nombres, comparar y fusionar; no reemplazar a ciegas.
3. Entregar a Codex `PROMPT-CODEX.md` (adaptar la ruta si se cambió). La primera fase es inventario, lectura y evaluación de brechas, sin modificar datos ni infraestructura.
4. Usar los catálogos CSV/JSON para construir trazabilidad, pruebas y seeds revisados; no son scripts de migración ejecutables.
5. Mantener estados de evidencia reales, documentar brechas, preservar resultados anteriores y ejecutar solo en laboratorio autorizado con datos sintéticos.

## Contenido

| Archivo | Propósito |
|---|---|
| AGENTS.md | Reglas de trabajo y límites para el agente. |
| PROMPT-CODEX.md | Encargo inicial listo para copiar. |
| docs/00–18 | 19 documentos de especificación, implementación y aceptación. |
| catalogos/decisiones.csv | 202 entradas D01–D202; distingue aprobaciones, ratificaciones y propuestas. |
| catalogos/matriz-roles-permisos.csv | Matriz exacta de 8 roles × 39 capacidades. |
| catalogos/roles-permisos.json | Catálogo semántico para comparación de seeds. |
| catalogos/pruebas.csv | Suite de escenarios de la conversación, inicialmente sin ejecutar en este paquete. |
| catalogos/gates.csv | Criterios candidatos de gates, a mapear con los existentes. |
| plantillas/ | Formatos para inventario, brechas, evidencia y trazabilidad. |

## Qué está aprobado y qué no

- Los seis bloques finales D100–D202 están aprobados explícitamente. Las 99 entradas anteriores se conservan con su estado y referencias cruzadas.
- Las decisiones D71 (permiso independiente de existencia) y D95 (justificación de rectificación como requisito aislado) permanecen propuestas. La protección de existencia y auditoría de cambios sí son obligatorias.
- Se preserva exactamente la matriz aprobada. Los códigos de permisos, tablas candidatas, formatos binarios y herramientas se contrastarán con el sistema real.
- No se incluye DDL ejecutable definitivo: falta inventario del esquema, migraciones existentes, versionado y configuración OpenBao. El documento 07 define el diseño físico de referencia y restricciones necesarias para elaborar DDL revisado.
- No se han ejecutado pruebas del proyecto ni inspeccionado su repositorio. No confundir `NOT_EXECUTED` de estas plantillas con ausencia de evidencias históricas: se importan tras verificar su procedencia y vigencia.
- Datos de ejemplo exclusivamente sintéticos. Ningún secreto real incluido.

Fecha de referencia de la presentación indicada para la PoC: 18-12-2026; confirmar calendario efectivo en el proyecto antes de planificar. No comprometer entrega por fecha sacrificando controles críticos.
