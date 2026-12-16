---
name: unijud-orchestrator
description: Coordina fases, backlog, dependencias, criterios de salida y continuidad de UNIJUD Security PoC; usar al iniciar, retomar o planificar una entrega.
---

# unijud-orchestrator

## Reglas compartidas
Lee las instrucciones AGENTS.md aplicables y, desde la raíz, SECURITY.md, docs/BASES-CONCURSO.md y docs/IMPLEMENTATION-PLAN.md (si están disponibles). No sustituyas decisiones aprobadas por propuestas. Solo entorno PoC aislado, datos sintéticos y recursos autorizados. No usar credenciales ni sistemas reales; no enviar información institucional a terceros. Registra bloqueos y no inventes evidencia. Respeta cambios ajenos. No desactives seguridad para conseguir pruebas verdes. No ejecutes acciones destructivas ni instalaciones externas sin autorización. Consulta las fuentes oficiales antes de afirmar versiones o requisitos normativos exactos.

## Procedimiento
1. Inspecciona instrucciones, Git, repositorios y documentos; identifica si existe trabajo en curso. No sobrescribas trabajo ajeno.
2. Genera o actualiza docs/discovery/PROJECT-ASSESSMENT.md, inventario y docs/IMPLEMENTATION-PLAN.md. Distingue decisiones propuestas, aprobadas y bloqueadas.
3. Planifica cortes pequeños por UC y riesgo. Coordina skills especializados según la tabla de rutas; si no hay subagentes disponibles, ejecuta las fases secuencialmente sin afirmar independencia.
4. Para cada fase, exige implementación, pruebas ejecutadas, evidencias, actualización de matriz y operación documentada. Mantén un registro de progreso en docs/PROGRESS.md con fecha UTC, estado, dependencias, siguiente acción y referencia al estado de código.
5. Aplica los ocho gates del plan. Prioriza UC-01 a UC-07 y pilares A–I antes de mejoras opcionales. Ante plazos insuficientes, declara pendientes sin degradar controles.
6. Solicita revisión independiente de cambios críticos cuando sea posible. La aprobación final pertenece al equipo humano.

## Rutas
- Diseño y STRIDE: unijud-architecture.
- Identidad/API/UI: unijud-identity-api.
- Motor de políticas: unijud-authorization.
- Cifrado: unijud-cryptography.
- Auditoría: unijud-audit.
- Pruebas: unijud-verification.
- Cadena de suministro: unijud-devsecops.
- Medición: unijud-performance.
- Entrega: unijud-evidence.
- Guía de levantamiento y observatorio de arranque: unijud-guia-rapida. Si el cambio toca comandos, puertos, cuentas, TOTP o el orden de contenedores, actualiza la guía y `observatory/data/guides.json` en el mismo corte.
- Modelo de datos, migraciones, restricciones y artefactos derivados: database-model-governance.
- Comentario de métodos: unijud-comentarios-metodo. Al crear o modificar un método, documenta propósito, detalle y observación en el mismo corte.

## Salida
Plan ajustado al repositorio, próximos pasos ejecutables y estado real de gates. Usa PENDIENTE, EN PROGRESO, IMPLEMENTADO, VERIFICADO, BLOQUEADO o NO APLICABLE.
