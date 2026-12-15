# AGENTS.md — Gobierno de la PoC UNIJUD

## Mandato

Construir, proteger, verificar, recuperar y demostrar un vertical slice judicial (consulta → política de reserva/sensibilidad → contenido protegido). Trabajar sobre la PoC existente, con bajo volumen de datos y foco en seguridad verificable. Leer primero `docs/00-MASTER-PLAN.md`, `docs/03-DECISION-REGISTER.md` y `docs/04-ROLES-PERMISSIONS.md` de este paquete. Si se incorpora al repositorio, ajustar rutas a la ubicación real y respetar instrucciones de AGENTS de mayor alcance.

## Reglas obligatorias

1. Antes de escribir código, inventariar repo, módulos, ramas y estado del working tree, DB/migraciones, APIs, identidades, roles, políticas, OpenBao, configuración y evidencias. No descartar trabajo ajeno ni modificar archivos no relacionados.
2. Respetar decisiones aprobadas y registrar desviaciones. D14 actualizado: ninguna autorización implícita al crear, pero ALLOW transversal preexistente puede cubrir causas futuras. DENY prevalece siempre; sin ALLOW, denegar. Ningún nombre de rol hace bypass.
3. Matriz funcional exacta del usuario: AS exporta pero no lee automáticamente; tramitador crea/exporta; juez no exporta ni crea en ese rol. No añadir capacidades sin aprobación. Códigos técnicos mapearlos con equivalencias demostradas.
4. Separar sujetos y personas judiciales, permisos y alcances, delegación y lectura, motor y criptografía. No pasar texto plano no autorizado al frontend. Mantener historia civil, procesal, causa y documentos. No sustituir por un RBAC simple.
5. Ningún secreto, token, clave, share, contenido judicial o respaldo sensible en repo, logs, trazas, evidencias o salidas del agente. Usar datos sintéticos y cuentas de laboratorio. No exponer OpenBao o Oracle públicamente; no desactivar TLS o seguridad para pasar pruebas.
6. No ejecutar DROP/TRUNCATE, borrado de volúmenes, purga de claves, cambios de sellado o restauración sobre instancia original ni cambios de producción sin autorización explícita. Respaldos compatibles y verificados antes de migraciones. No imprimir material de desbloqueo; custodia fuera del agente.
7. No alterar los controles para lograr build o pruebas verdes. No usar mocks como evidencia E2E. No declarar pruebas PASSED si no fueron realmente ejecutadas y no existe evidencia verificable. Mantener IDs previos de gates/tests o mapearlos.
8. Cambios acotados, reproducibles y revisables; no reemplazar stack/herramientas existentes sin necesidad. Maven y tooling de build no son el foco funcional; no ignorar vulnerabilidades aplicables. Registrar alcance y riesgo de hallazgos auxiliares.
9. Ante conflicto de arquitectura, incompatibilidad de versión, falta de aprobación o prueba fallida: documentar evidencia, impacto, alternativas y bloqueo. No inventar resultados ni decidir silenciosamente. Puede continuar en tareas independientes no bloqueadas.
10. Mantener frontend, backend y observatorio iniciables de forma independiente; preservar mecanismos de inicio existentes. Documentar un inicio conjunto con opción Docker o procesos locales separados si ya es parte del flujo del proyecto. No asumir nombres/rutas de scripts.

## Secuencia de trabajo

- Fase 0: inventario solo lectura y reporte de brechas, matriz decisión→componente→prueba→evidencia. Marcar IMPLEMENTADO solo tras inspección, VERIFICADO solo con pruebas vigentes.
- Fase 1: plan incremental con dependencias, cambios de DB, riesgos, rollback/forward-fix y gates; solicitar aprobación para acciones destructivas o nuevas reglas.
- Fases siguientes: implementar por vertical slices, ejecutar suite, guardar evidencia sanitizada; actualizar observatorio y documentación según resultados efectivos.

## Definición de terminado

Un requisito no está terminado hasta que código y configuración cumplen el contrato, pruebas negativas y positivas pasan en entorno representativo, evidencia está asociada a commit/configuración, riesgos están documentados y documentación coincide con la implementación. Si el entorno impide verificar, marcar BLOCKED con causa y no reportar éxito. La aceptación final exige gates críticos, no solo promedio de madurez.
