---
name: unijud-tactics-techniques
description: Evalúa nuevas tácticas o técnicas de seguridad para la PoC UNIJUD y actualiza de forma trazable el código, el Observatorio, la documentación y las pruebas cuando aportan una mejora real.
---

# unijud-tactics-techniques

Usar cuando aparezca una nueva táctica, técnica, patrón, herramienta o práctica que pueda mejorar un control, pilar, caso de uso, evidencia o capacidad de réplica de la PoC.

## Objetivo

Convertir una mejora candidata en un cambio verificable y reutilizable, sin presentar una recomendación como control implementado. La aceptación final sigue correspondiendo al equipo humano.

## Flujo obligatorio

1. Leer `AGENTS.md`, `SECURITY.md`, `docs/BASES-CONCURSO.md`, `docs/IMPLEMENTATION-PLAN.md` y el skill especializado que corresponda al área afectada.
2. Identificar la táctica o técnica, el problema que resuelve, el pilar A–I, los UC-01–UC-07 y los riesgos relacionados. Registrar si es propuesta, implementada, verificada, bloqueada o no aplicable.
3. Revisar primero el código, los ADR, el catálogo del Observatorio, la matriz de pruebas y la evidencia existente. No duplicar controles ni sobrescribir cambios ajenos.
4. Evaluar impacto y costo: seguridad, privacidad, rendimiento, operabilidad, dependencia nueva, superficie expuesta, reversibilidad y compatibilidad con el stack aprobado.
5. Si la mejora es pertinente, actualizar en el mismo corte los artefactos aplicables:
   - implementación y configuración;
   - `observatory/data` y la vista correspondiente, incluyendo estado, alcance y brechas;
   - matriz de trazabilidad, plan vivo y/o ADR;
   - pruebas positivas y negativas;
   - evidencia reproducible y guía operativa si cambian comandos, puertos, cuentas o despliegue.
6. Ejecutar las pruebas reales relevantes. Una prueba narrada, un mock o una configuración presente no equivale a VERIFICADO.
7. Publicar la mejora en el Observatorio separando siempre:
   - logrado y evidencia;
   - no considerado o fuera de alcance;
   - pendiente técnico para el objetivo completo;
   - requisitos mínimos, buenas prácticas y consideraciones de réplica.
8. Actualizar `docs/PROGRESS.md` con fecha UTC, estado, alcance, comandos, resultado, entorno, revisión/commit y riesgos residuales.
9. Validar el observatorio con `npm test`, `npm run validate` y `npm run build` cuando se modifique su catálogo o frontend.

## Reglas de decisión

- No incorporar una técnica solo por ser novedosa: debe resolver una brecha o mejorar una capacidad demostrable.
- No debilitar autenticación, autorización, cifrado, auditoría o controles de fallo cerrado para mejorar rendimiento o facilidad de demo.
- No introducir infraestructura externa, credenciales reales, datos reales ni dependencias opacas sin autorización explícita y justificación documentada.
- Si no puede probarse en el entorno autorizado, dejarla como `PENDIENTE` o `BLOQUEADO`, indicando causa, impacto y alternativa.
- Si afecta persistencia, relaciones, migraciones, restricciones o seguridad de la información, usar `database-model-governance` y sincronizar sus artefactos derivados.
- Si afecta identidad/API/UI, autorización, criptografía, auditoría, rendimiento, suministro o evidencia, usar además el skill especializado correspondiente.

## Formato mínimo de registro

Toda mejora aceptada debe poder responder:

```text
Técnica:
Problema/brecha que resuelve:
Pilar y UC:
Estado:
Cambio realizado:
Prueba ejecutada:
Evidencia:
Beneficio de réplica:
Costo/riesgo residual:
Siguiente decisión humana:
```

No declarar cumplimiento normativo, madurez objetivo o superación total del concurso únicamente por agregar la técnica al catálogo.
