# ADR-017 — Alcance de cadena de suministro en la PoC

**Estado:** APROBADO PARA LA PoC · 17 de diciembre de 2026  
**Decisores:** equipo de la PoC  
**Ámbito:** backend, frontend, build, dependencias, imágenes y evidencias del laboratorio aislado.

## Decisión

La PoC debe demostrar controles técnicos reproducibles sobre la cadena de
suministro que estén dentro del repositorio y del laboratorio autorizado:
inventario de dependencias, build reproducible, revisión de configuración,
pruebas, evidencia de procedencia y controles de imágenes/secretos cuando
existan en el entorno de la PoC.

La aceptación institucional no forma parte del alcance de esta PoC. Quedan
fuera de este corte, sin constituir incumplimiento de la demostración técnica:

- aprobación formal de riesgos y excepciones;
- repositorios corporativos y custodias institucionales;
- responsables y SLA institucionales de remediación;
- DBA, retención, continuidad y recuperación productiva;
- certificaciones, HSM/TDE productivo e integración con el IdP institucional.

## Consecuencias

El Observatorio marcará esos elementos como **fuera de alcance / pendiente de
producción**, nunca como control técnico verificado. Los controles técnicos de
la PoC sí requieren prueba y evidencia; una descripción o mock no cierra un
gate. La clasificación “no bloqueante para la PoC” tampoco significa resuelto
ni aceptado institucionalmente.

Esta decisión debe reconciliarse con `SECURITY.md`, `docs/IMPLEMENTATION-PLAN.md`
y los ADR de Oracle, auditoría y criptografía cuando se actualicen los gates.

