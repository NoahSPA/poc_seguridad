---
name: unijud-architecture
description: Diseña o revisa arquitectura modular, fronteras de confianza, STRIDE, ADR y controles ASVS de UNIJUD.
---

# unijud-architecture

## Reglas compartidas
Lee las instrucciones AGENTS.md aplicables y, desde la raíz, SECURITY.md, docs/BASES-CONCURSO.md y docs/IMPLEMENTATION-PLAN.md (si están disponibles). No sustituyas decisiones aprobadas por propuestas. Solo entorno PoC aislado, datos sintéticos y recursos autorizados. No usar credenciales ni sistemas reales; no enviar información institucional a terceros. Registra bloqueos y no inventes evidencia. Respeta cambios ajenos. No desactives seguridad para conseguir pruebas verdes. No ejecutes acciones destructivas ni instalaciones externas sin autorización. Consulta las fuentes oficiales antes de afirmar versiones o requisitos normativos exactos.

## Procedimiento
1. Inventaría activos, actores, flujos, componentes, dependencias y superficies expuestas; usa diagramas Mermaid y fronteras explícitas.
2. Identifica amenazas STRIDE y escenarios de abuso por UC; vincula amenazas a controles, pruebas y riesgos residuales.
3. Evalúa monolito modular, PEP/PDP, puertos/adaptadores, separación de identidad, dominio, autorización, auditoría y cifrado. No impongas infraestructura distribuida sin necesidad demostrada.
4. Diseña separación de privilegios y dependencias; documenta invariantes, comportamiento ante fallos y reglas comprobables con pruebas de arquitectura.
5. Usa ASVS 5.0 como referencia; verifica edición, identificadores y aplicabilidad en fuentes oficiales. Objetivo L2 aplicable y controles L3 relevantes, sin declaración de cumplimiento no verificada.
6. Registra alternativas y tradeoffs en ADR. DA-03 quedó cerrada para la PoC en ADR-015: Java 25 y cortes `features`/`shareds` dentro del monolito. El arquetipo institucional es referencia de carpetas, no una plataforma que esta PoC deba copiar. Siguen pendientes de equipo la firma de dispositivo, las claves, la revocación concurrente y el despliegue.

## Salida
ARCHITECTURE.md, DATA-FLOW.md, THREAT-MODEL.md, ADR y ASVS-MATRIX.md. Criterio: cada amenaza relevante tiene control, prueba y riesgo residual explícito.
