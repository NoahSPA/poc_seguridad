---
name: unijud-authorization
description: Implementa o revisa RBAC, ABAC, PDP/PEP, permisos dinámicos, delegaciones y revocación de recursos judiciales en UNIJUD.
---

# unijud-authorization

## Reglas compartidas
Lee las instrucciones AGENTS.md aplicables y, desde la raíz, SECURITY.md, docs/BASES-CONCURSO.md y docs/IMPLEMENTATION-PLAN.md (si están disponibles). No sustituyas decisiones aprobadas por propuestas. Solo entorno PoC aislado, datos sintéticos y recursos autorizados. No usar credenciales ni sistemas reales; no enviar información institucional a terceros. Registra bloqueos y no inventes evidencia. Respeta cambios ajenos. No desactives seguridad para conseguir pruebas verdes. No ejecutes acciones destructivas ni instalaciones externas sin autorización. Consulta las fuentes oficiales antes de afirmar versiones o requisitos normativos exactos.

## Procedimiento
1. Define contrato de decisión sujeto/acción/recurso/contexto y resultado con reasonCode, policyVersion y decisionId. Determina identidad y sensibilidad en servidor.
2. Aplica restricciones y denegaciones explícitas antes de permisos base y grants actuales. Evalúa cada request; no cachees decisiones inicialmente. Separa administración de permisos de lectura reservada.
3. Modelo grant: otorgante, beneficiario, recurso, acción, inicio, expiración, motivo, ticket si aplica, revocación, responsable. Verifica autoridad de otorgamiento, alcance y TTL; sin auto-otorgamiento ni subdelegación inicial.
4. Define y prueba pérdida de autoridad del otorgante, cambios de roles, concurrencia y revocación confirmada. Usa reloj inyectable UTC para determinismo. Registra decisión respecto a solicitudes ya en curso.
5. UC-04: simulación por defecto sintética; acceso excepcional solo a fixture protegido representativo, con grant administrativo temporal. Nunca usar datos reales.
6. Usa matrices de decisiones y pruebas unitarias parametrizadas e integración para aislamiento, grants y fallos del repositorio. Verifica denegación segura y ausencia de liberación de contenido sin permiso.

## Salida
Motor de políticas, gestión grants, ADR de semántica, pruebas y evidencia. Criterio: permisos actuales por solicitud, sin acceso indebido en escenarios verificados.
