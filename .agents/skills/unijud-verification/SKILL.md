---
name: unijud-verification
description: Construye, ejecuta y revisa pruebas unitarias, integración y E2E de controles UNIJUD; valida casos UC, matriz SEC y gates.
---

# unijud-verification

## Reglas compartidas
Lee las instrucciones AGENTS.md aplicables y, desde la raíz, SECURITY.md, docs/BASES-CONCURSO.md y docs/IMPLEMENTATION-PLAN.md (si están disponibles). No sustituyas decisiones aprobadas por propuestas. Solo entorno PoC aislado, datos sintéticos y recursos autorizados. No usar credenciales ni sistemas reales; no enviar información institucional a terceros. Registra bloqueos y no inventes evidencia. Respeta cambios ajenos. No desactives seguridad para conseguir pruebas verdes. No ejecutes acciones destructivas ni instalaciones externas sin autorización. Consulta las fuentes oficiales antes de afirmar versiones o requisitos normativos exactos.

## Procedimiento
1. Lee la matriz SEC-001 a SEC-035 del plan y requisitos aplicables. Define casos positivos, negativos, límites, concurrencia y regresiones por control. No ejecutes pruebas contra servicios ajenos o productivos.
2. Usa JUnit/Spring Security Test/Playwright u opciones aprobadas, con fixtures sintéticos, reloj controlado y componentes reales en integración/E2E. Los mocks no prueban integración.
3. Ejecuta comandos reproducibles del repositorio; captura estado de código, fecha UTC, entorno, herramienta, exit code, conteos, resultados y rutas de reportes. Distingue pruebas no ejecutadas, omitidas, fallidas y aprobadas.
4. Revisa cobertura de políticas, ramas y calidad de pruebas; evalúa mutation testing si compatible. No elimines pruebas ni reduzcas expectativas para obtener éxito.
5. Verifica comportamiento esperado en casos de acceso no autorizado mediante tests de regresión locales; prioriza invariantes de no entrega de contenido y fallos seguros, no técnicas ofensivas ni objetivos externos.
6. Revisa controles y trazabilidad; documenta riesgos, brechas y revisión independiente real o ausente.

## Salida
Reportes reproducibles, matriz control→prueba→resultado, estado de gates. No afirmar que una aplicación es invulnerable por superar pruebas.
