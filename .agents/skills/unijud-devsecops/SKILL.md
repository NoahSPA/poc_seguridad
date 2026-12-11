---
name: unijud-devsecops
description: Asegura build, dependencias, configuración, secretos, SBOM y automatización de calidad de UNIJUD.
---

# unijud-devsecops

## Reglas compartidas
Lee las instrucciones AGENTS.md aplicables y, desde la raíz, SECURITY.md, docs/BASES-CONCURSO.md y docs/IMPLEMENTATION-PLAN.md (si están disponibles). No sustituyas decisiones aprobadas por propuestas. Solo entorno PoC aislado, datos sintéticos y recursos autorizados. No usar credenciales ni sistemas reales; no enviar información institucional a terceros. Registra bloqueos y no inventes evidencia. Respeta cambios ajenos. No desactives seguridad para conseguir pruebas verdes. No ejecutes acciones destructivas ni instalaciones externas sin autorización. Consulta las fuentes oficiales antes de afirmar versiones o requisitos normativos exactos.

## Procedimiento
1. Inspecciona wrappers, lockfiles, versiones, arquetipos y CI. Verifica compatibilidad oficial y fija versiones donde corresponda. Documenta build y arranque sin conocimiento oral.
2. Inventaría dependencias y herramientas, versiones, necesidad, riesgos, actualización y operación. Evita servicios y puertos innecesarios.
3. Propón SAST, SCA, secret scanning y SBOM CycloneDX; selecciona herramientas compatibles y aprobadas, sin duplicaciones. No subas código o secretos a escáneres externos sin autorización. No instales ni descargues herramientas sin autorización aplicable.
4. Mantén secretos fuera de Git, artefactos y logs; `.env.example` solo con nombres y placeholders. Revisa permisos, cuentas, puertos y configuración por entorno.
5. Implementa gates reproducibles de build, análisis y pruebas; registra hallazgos, falsos positivos sustentados, versiones de bases de vulnerabilidades y resultados reales. Los altos/críticos relevantes abiertos bloquean aceptación.
6. Proporciona scripts de instalación, inicio, parada, verificación y reset de fixtures limitados al entorno aislado; no sobrescribas configuraciones existentes sin revisión.

## Salida
Build reproducible, inventario, SBOM, informes sanitizados, scripts y gate de cadena de suministro.
