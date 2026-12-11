---
name: unijud-performance
description: Mide latencia, coste de controles, concurrencia moderada y resiliencia de UNIJUD PoC sin desactivar seguridad.
---

# unijud-performance

## Reglas compartidas
Lee las instrucciones AGENTS.md aplicables y, desde la raíz, SECURITY.md, docs/BASES-CONCURSO.md y docs/IMPLEMENTATION-PLAN.md (si están disponibles). No sustituyas decisiones aprobadas por propuestas. Solo entorno PoC aislado, datos sintéticos y recursos autorizados. No usar credenciales ni sistemas reales; no enviar información institucional a terceros. Registra bloqueos y no inventes evidencia. Respeta cambios ajenos. No desactives seguridad para conseguir pruebas verdes. No ejecutes acciones destructivas ni instalaciones externas sin autorización. Consulta las fuentes oficiales antes de afirmar versiones o requisitos normativos exactos.

## Procedimiento
1. Define entorno, hardware, versiones, tamaños, carga y duración. Usa datasets pequeños sintéticos, no usuarios reales ni sistemas externos. Establece límites de prueba y detén ante saturación inesperada.
2. Mide p50/p95/p99, CPU, memoria, errores, duración de authz, grants, cifrado y auditoría. Distingue tiempo de servicio y de extremo a extremo. Usa warmup y repeticiones comparables.
3. Empieza con 1 usuario y aumenta de forma controlada a 10/25/50 solo si el entorno lo permite. Objetivos propuestos del plan no son SLA ni resultados.
4. Evalúa fallos controlados de dependencias mediante entorno local aislado o fixtures de integración; verifica que no se entregue contenido protegido y que eventos obligatorios sean durables según contrato.
5. No desactives controles ni uses caché de permisos que debilite revocación. Justifica optimizaciones a partir de mediciones; conserva comparabilidad.
6. Reporta mediciones reales, variación, limitaciones y cambios recomendados; no extrapoles capacidad productiva.

## Salida
PERFORMANCE-REPORT.md, comandos, archivos de resultados y evidencia de resiliencia; gate de rendimiento con objetivos evaluados.
