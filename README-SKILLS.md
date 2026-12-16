# UNIJUD Security PoC — paquete de skills para Codex

Versión 1.0.0 · 10 de diciembre de 2026 · Instrucciones en español.

## Instalación segura
Descomprime en una carpeta temporal. Copia `.agents/skills/` a la raíz del repositorio. Si ya tienes skills con los mismos nombres, revisa y combina antes de reemplazarlos. Los archivos AGENTS.md, SECURITY.md y docs/ son contexto del handoff anterior incluido por conveniencia: revisa y fusiona manualmente si existen. No se incluyen secretos, scripts ejecutables ni instaladores. No es necesario instalar herramientas para leer los skills.

Codex descubre los skills de proyecto en `.agents/skills/`. Invócalos con `$unijud-orchestrator` o mediante el selector de skills. Si tu cliente no los lista, abre una sesión nueva en la raíz y verifica la configuración de descubrimiento.

## Primer prompt
```
$unijud-orchestrator
Estudia las bases y el plan. Inspecciona el repositorio en modo diagnóstico, sin modificar código ni infraestructura. Identifica brechas, decisiones pendientes y fases priorizadas. Genera el diagnóstico y backlog con trazabilidad. No declares controles verificados sin pruebas reales.
```

## Skills incluidos
- `$unijud-orchestrator` — Coordina fases, backlog, dependencias, criterios de salida y continuidad de UNIJUD Security PoC; usar al iniciar, retomar o planificar una entrega.
- `$unijud-architecture` — Diseña o revisa arquitectura modular, fronteras de confianza, STRIDE, ADR y controles ASVS de UNIJUD.
- `$unijud-identity-api` — Implementa o revisa identidad, sesiones, seguridad HTTP, Angular, DTOs y APIs de la PoC; pilares A, C, D y H.
- `$unijud-authorization` — Implementa o revisa RBAC, ABAC, PDP/PEP, permisos dinámicos, delegaciones y revocación de recursos judiciales en UNIJUD.
- `$unijud-cryptography` — Diseña y verifica cifrado envelope AES-GCM, proveedor de claves, rotación y protección de datos reservados en UNIJUD.
- `$unijud-audit` — Implementa o revisa auditoría forense, pesquisa, correlación, durabilidad y separación de logs de UNIJUD.
- `$unijud-verification` — Construye, ejecuta y revisa pruebas unitarias, integración y E2E de controles UNIJUD; valida casos UC, matriz SEC y gates.
- `$unijud-devsecops` — Asegura build, dependencias, configuración, secretos, SBOM y automatización de calidad de UNIJUD.
- `$unijud-performance` — Mide latencia, coste de controles, concurrencia moderada y resiliencia de UNIJUD PoC sin desactivar seguridad.
- `$unijud-evidence` — Consolida evidencias, matriz ASVS, madurez, manual operativo, registro de IA e informe ejecutivo y demo de UNIJUD.
- `$unijud-guia-rapida` — Actualiza la guía rápida y el catálogo del observatorio cuando cambia Docker, el front, el back, las tablas o la carga de datos sintéticos.
- `$unijud-comentarios-metodo` — Documenta cada método con propósito, detalle de lo que hace y una observación al crearlo o modificarlo.
- `$database-model-governance` — Mantiene sincronizados el modelo Oracle, las migraciones, el glosario, el diccionario, los diagramas, los datos sintéticos, las pruebas y el Observatorio.

## Límites
Los skills son procedimientos y no crean subagentes, permisos ni automatizaciones por sí solos. No se ha ejecutado Codex ni verificado la implementación de UNIJUD. Los documentos de contexto son propuestas del handoff anterior; revisar contra las bases originales. Todos los controles deben verificarse en el entorno autorizado. La revisión humana sigue siendo obligatoria.

Referencia de formato y ubicación: https://developers.openai.com/blog/skills-agents-sdk y https://developers.openai.com/plugins/concepts/skills
