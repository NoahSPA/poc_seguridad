---
name: unijud-audit
description: Implementa o revisa auditoría forense, pesquisa, correlación, durabilidad y separación de logs de UNIJUD.
---

# unijud-audit

## Reglas compartidas
Lee las instrucciones AGENTS.md aplicables y, desde la raíz, SECURITY.md, docs/BASES-CONCURSO.md y docs/IMPLEMENTATION-PLAN.md (si están disponibles). No sustituyas decisiones aprobadas por propuestas. Solo entorno PoC aislado, datos sintéticos y recursos autorizados. No usar credenciales ni sistemas reales; no enviar información institucional a terceros. Registra bloqueos y no inventes evidencia. Respeta cambios ajenos. No desactives seguridad para conseguir pruebas verdes. No ejecutes acciones destructivas ni instalaciones externas sin autorización. Consulta las fuentes oficiales antes de afirmar versiones o requisitos normativos exactos.

## Procedimiento
1. Define catálogo de eventos y esquema con identidad, referencia no reutilizable de sesión, acción/recurso, decisión/resultado, request ID, versión de política, UTC, IP y UA, dispositivo si aplica. Minimiza datos y sanitiza campos.
2. Separa logs operacionales de auditoría; no registrar contenido reservado ni secretos, ni confiar en cabeceras de proxy sin frontera verificada.
3. Para acceso reservado persiste auditoría crítica durable antes de entregar contenido; si falla, deniega. Diferencia autorización de entrega real. Cambios de grants y su evento deben ser atómicos.
4. Define privilegios append-only para la cuenta de aplicación, separación de credenciales y límites frente a administradores privilegiados; no afirmes inmutabilidad absoluta. Si H2 no permite demostrar separación requerida, registra brecha y alternativa.
5. Pesquisa restringida a auditor con filtros acotados, paginación y auditoría de la propia consulta; protege datos de auditoría.
6. Verifica persistencia, correlación, aislamiento, reinicio, fallo de auditoría y ausencia de secretos mediante tests locales y revisión de reportes.

## Salida
AUDIT-EVENT-CATALOG.md, esquema, política de retención propuesta, pruebas y evidencia. Cero pérdida de eventos críticos en escenarios verificados.
