---
name: unijud-evidence
description: Consolida evidencias, matriz ASVS, madurez, manual operativo, registro de IA e informe ejecutivo y demo de UNIJUD.
---

# unijud-evidence

## Reglas compartidas
Lee las instrucciones AGENTS.md aplicables y, desde la raíz, SECURITY.md, docs/BASES-CONCURSO.md y docs/IMPLEMENTATION-PLAN.md (si están disponibles). No sustituyas decisiones aprobadas por propuestas. Solo entorno PoC aislado, datos sintéticos y recursos autorizados. No usar credenciales ni sistemas reales; no enviar información institucional a terceros. Registra bloqueos y no inventes evidencia. Respeta cambios ajenos. No desactives seguridad para conseguir pruebas verdes. No ejecutes acciones destructivas ni instalaciones externas sin autorización. Consulta las fuentes oficiales antes de afirmar versiones o requisitos normativos exactos.

## Procedimiento
1. Recopila reportes reales y verifica que correspondan a la versión evaluada. Incluye fecha UTC, commit o hash, comando, entorno, resultado y referencia; excluye secretos y contenido protegido.
2. Completa matriz control, pilar, UC, amenaza, ASVS exacto verificado, implementación, prueba, evidencia, estado y riesgo. No confundir aplicabilidad evaluada con cumplimiento.
3. Evalúa gates de forma explícita y registra bloqueos. Usa madurez interna 0 inexistente, 1 diseñado, 2 implementado, 3 verificado, 4 medido, 5 operable; no permite compensar fallos críticos.
4. Prepara guía de arranque, pruebas, rotación, diagnóstico y reset de fixtures; valida que otro integrante pueda operar el demo de 15–25 min. No afirmes ensayo realizado si no ocurrió.
5. Informe ejecutivo: alcance, resultados reales, brechas, riesgos residuales, coste de controles, decisiones y siguiente evolución. Documenta uso de IA, revisión humana y herramientas justificadas.
6. Prepara guion con UC-01 a UC-07, denegación comprobable, evidencia en BD/auditoría y métricas; si falta evidencia, identifícala como pendiente.

## Salida
Informe ejecutivo, manual, guion, matriz y registro IA. La decisión de aceptación corresponde al equipo humano.
