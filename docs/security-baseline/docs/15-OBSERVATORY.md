# Observatorio de seguridad independiente

D193,D194,D195. Componente iniciable de forma independiente, con documentación propia, capaz de mostrar evidencia persistida aunque el frontend judicial no esté disponible. No bypass para consultar expedientes ni OpenBao. Reutilizar observatorio existente. Aplicar permisos y políticas de acceso; si no existe capacidad aprobada para una vista, bloquear y proponer mapeo, no conceder privilegios nuevos automáticamente.

| Módulo | Contenido mínimo |
|---|---|
| Resumen ejecutivo | Estado real de gates y controles críticos, cobertura, riesgos y fecha de evidencia. |
| Arquitectura | Componentes, límites de confianza, flujos, versiones, diagramas y decisiones. |
| Identidad/RBAC | Matriz aprobada vs efectiva, ámbitos y cobertura de pruebas. |
| Políticas | ALLOW/DENY, vigencia, herencia, ámbitos y simulación protegida. |
| Datos | Modelo real vs diseño, integridad y cobertura de cifrado por inventario. |
| Criptografía | Inventario no secreto, estado de claves/rotación, reindexación y fallos. |
| Auditoría | Eventos correlacionados y resultados de verificación de integridad. |
| Pruebas | Estado, duración, cobertura, run IDs, evidencia y trazabilidad. |
| DR | Conjuntos compatibles, últimas pruebas, RPO/RTO objetivos vs medidos. |
| Madurez y riesgos | Niveles 0–5 con evidencias, ponderación, excepciones y bloqueos. |

Explorador PDP: decisión ID, acción, sujeto/recurso opaco, ámbito, revisión, políticas/reglas aplicables y fundamento, estado de crypto/entrega. No mostrar recursos o reglas que el usuario no pueda consultar; redactar metadatos sensibles. Simulaciones explícitamente identificadas como tales, no persistirlas como pruebas reales. Resultados crudos sanitizados y con acceso controlado.

## Datos y comportamiento

Alimentar desde manifiestos/versiones/evidencias verificadas, no porcentajes hardcodeados. Mostrar estados SIN EVALUAR/NOT_EXECUTED/BLOCKED/STALE cuando falten datos. Distinguir objetivos de mediciones. Drill-down a evidencia y requisito, filtros por run/gate/dominio/fecha, historial de regresiones, fecha de última validación. No incluir credenciales, contenido judicial, shares, cuerpos sensibles ni rutas privadas. Si backend de evidencia no disponible, mostrar última evidencia con fecha y aviso de obsolescencia, no estado verde inferido.

## Operación

Guía de inicio individual (dependencias, configuración, acceso, health, stop), inicio conjunto según scripts reales, separación de secretos. Probar autenticación, denegación de vista no autorizada, sanitización, datos inexistentes, evidencia inválida/obsoleta y consistencia de agregaciones. Verificar que fallo crítico impida aceptación aun con madurez alta. Estado actual del observatorio no inspeccionado en este paquete.
