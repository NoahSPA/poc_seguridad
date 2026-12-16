# Resumen ejecutivo

Dictamen: **APROBACIÓN CONDICIONADA**. Confianza **media**. Esto aprueba, con condiciones, una PoC de concurso. No autoriza operación productiva.

Fecha de la pasada: 15 de diciembre de 2026. Línea base: commit `aafc1992050e60911607a695676080c8ab09912a` más un árbol de trabajo sucio. El observatorio sigue declarando el corte `43c74b8` como árbol actual (`observatory/data/project.json`).

## Qué se sostiene

El flujo histórico de consulta, reserva, sobre AES-GCM, sesión y bitácora tiene evidencias publicadas de cortes anteriores (SEC-001 a SEC-035 en `docs/IMPLEMENTATION-PLAN.md`). Esas evidencias no se reejecutaron sobre el árbol vigente.

## Qué no se sostiene

El vertical `features/modelo` entrega contenido en `ModeloServicio.descargar` sin bitácora y persiste permisos sin evento (SEC-2001). El AAD no distingue documento ni versión: el probe JCA acepta el intercambio dentro de la misma causa (SEC-2002). La versión de KEK de una modificación se copia del registro anterior (SEC-2005). Transit no gobierna ese cifrado (SEC-2003). La recuperación conjunta no se ensayó (SEC-2004). Los gates automáticos no comparan la huella del árbol (SEC-3001).

## Condiciones

1. La demo de cumplimiento usa solo el flujo con bitácora previa, o el modelo incorpora esa obligación y se revalida.
2. G1–G7 del observatorio no se presentan como aprobación del árbol del 15-12 hasta repetir las pruebas.
3. La recuperación Transit no se declara cumplida.
4. G8 sigue pendiente de una persona del equipo.

Fuente estructurada: `data/`. La reauditoría queda abierta: no hubo corrección que cerrar.
