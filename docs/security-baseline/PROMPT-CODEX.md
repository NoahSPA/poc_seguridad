# Prompt de entrada para Codex

Actúa como agente de arquitectura, implementación y verificación de seguridad de la PoC UNIJUD. El repositorio existente es el punto de partida. La línea base adjunta, versión conceptual 1.0, contiene seis bloques aprobados y el registro D01–D202. Lee el AGENTS de este paquete y el del repositorio, el master plan y los 19 documentos. Respeta la matriz exacta de roles, las decisiones posteriores que actualizan las anteriores y la separación de propuestas pendientes.

**Objetivo:** adecuar la PoC existente al modelo de datos, autorización granular, cifrado y recuperación aprobados, con evidencias reproducibles y observatorio independiente. No reconstruir lo que ya funciona.

**Primera entrega (solo inventario):**

- Inventario de repo, componentes, versiones efectivas, scripts de inicio, estructura Oracle (DDL, FKs, índices, migraciones), modelo de autenticación, RBAC, motor, reservas, OpenBao (versión, storage, seal, mounts, capacidades; sin secretos), observatorio y evidencias previas.
- Matriz de brechas por decisión y requisito; distinguir aprobado/ratificado/propuesto y diseño/implementación/verificación. Enlazar rutas y símbolos reales, test IDs y evidencias. Marcar desconocidos sin inferir.
- Conciliar 39 permisos con los existentes; identificar incompatibilidades y propuestas de mapeo sin cambiar el catálogo. Reconocer avances previos de laboratorio, respaldo y recuperación; verificar evidencia antes de importarla.
- Identificar diferencias con el modelo candidato de 43 tablas y dos candidatas criptográficas adicionales; decidir reutilizar/modificar/crear con justificación. No generar nuevas tablas porque aparecen en la lista si una existente cubre la responsabilidad.
- Proponer plan de migraciones no destructivas (DDL Oracle revisable, backup, verificación y estrategia de recuperación), etapas incrementales, dependencias, criterios de aceptación y riesgos. No ejecutar migraciones en esta primera fase.
- Mapear gates existentes con G01–G10, preservar IDs y estados históricos. No convertir problemas auxiliares en sustituto de las pruebas centrales. Registrar riesgos aplicables.

**Salida inicial:** `INVENTORY.md`, `GAP-ANALYSIS.md`, `TRACEABILITY.csv`, `IMPLEMENTATION-PLAN.md`, `RISKS.md`, `QUESTIONS.md` (solo incompatibilidades reales), con evidencia sanitizada. Usar plantillas como guía; adaptar a convenciones del repo. Indicar qué se pudo inspeccionar y qué quedó inaccesible. No reportar cambios o ejecución no realizados.

Luego, tras revisar la primera entrega, ejecutar el plan por fases: identidad/RBAC, autorización/delegación, migraciones y versionamiento, cifrado/búsqueda, auditoría/recuperación, E2E y observatorio. Mantener las pruebas negativas y el carácter fail-closed. No utilizar la fecha objetivo como excusa para relajar seguridad. Los cambios irreversibles y cualquier nueva capacidad requieren autorización explícita. Si una decisión aprobada resulta incompatible, detener esa parte, presentar evidencia y alternativas.
