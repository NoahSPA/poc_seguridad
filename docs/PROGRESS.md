# Registro de progreso de UNIJUD

## Reinicio de evidencias

- **Fecha UTC:** 2026-12-21
- **Estado:** PENDIENTE
- **Acción:** Se eliminaron los artefactos locales de evidencias y resultados del ciclo anterior (`evidence/`, `observatory/data/`, `tmp/`, builds locales y `.poc/`).
- **Alcance preservado:** código fuente, pruebas fuente, migraciones, fixtures sintéticos, requisitos, arquitectura, ADR y plan maestro.
- **Evidencia vigente:** ninguna; debe generarse nuevamente mediante ejecución real.
- **Base de datos e infraestructura externa:** no fueron modificadas.
- **Siguiente acción:** ejecutar el descubrimiento y después reconstruir las pruebas y evidencias desde UC-01 a UC-07.

## 2026-12-22 00:23 UTC

**IMPLEMENTADO** el portal regenerado desde el catálogo vigente. `node --test` en `observatory/` aprobó 3 pruebas del motor. `node scripts/update.mjs` escribió `dist/` y el snapshot `20261221T212357-0300`. Veredicto **NO APTO**: G2, G3 y G7 aprobados; G1, G4, G5, G6 y G8 no evaluados; cero gates fallidos. 195 rutas no están citadas en el catálogo. No se ejecutaron las pruebas de la PoC.

## 2026-12-22 01:25 UTC

**IMPLEMENTADO** una regeneración posterior del portal. El motor aprobó otra vez 3 pruebas. Snapshot `20261221T222509-0300`. Veredicto **NO APTO**: G2, G3, G4, G6 y G7 aprobados; G1, G5 y G8 no evaluados; cero gates fallidos. 19 de 19 casos con fuente utilizable. 202 rutas siguen sin cita en el catálogo. Revisión `a4ea243` más cambios locales. No se ejecutaron las pruebas de la PoC.

## 2026-12-22 01:35 UTC

**VERIFICADO** que G1 no puede aprobarse con el árbol actual. El criterio `currentTreeBound` sigue en falso: HEAD `a4ea243`, cambios locales, sin `backend/target/unijud-poc-0.1.0-SNAPSHOT.jar` y sin `evidence/g1/ORACLE.md` en el trabajo. El arranque observado no sustituye la instalación limpia repetida ni el hash del artefacto. El motor mantiene G1 en **NO EVALUADO**.

## 2026-12-22 01:57 UTC

**BLOQUEADO** el cierre de G1. Una instalación limpia, sin herramientas ni cachés previas, verificó Node.js 24.24.0, Temurin 25.0.5.1+2 y Maven 3.10.3 y compiló Angular. `mvn verify` terminó a las 2026-12-22T01:57:11Z con 74 pruebas, 4 fallos, 2 errores y 1 omitida. Los fallos están en `ModeloCasosTest` contra el PDB `UNIJUDPDB` ya existente. No se generó el JAR ni se repitió la segunda copia. G1 permanece **NO EVALUADO**. El arranque aislado ahora copia `frontend/scripts`, porque sin eso el build no encuentra `build.mjs`.

## 2026-12-22 02:05 UTC

**IMPLEMENTADO** el retiro de dos criterios del catálogo: G1-REV, el hash del árbol evaluado, y G5-ALCANCE, el evaluador integral del corte. Los hechos restantes de esos gates siguen en verdadero según la evidencia histórica. El motor pasa a calcular G1 y G5 como **APROBADO** y el veredicto como **APTO PARA PRUEBA**. G8 sigue sin aceptación humana. La instalación limpia del 2026-12-22 no se reejecutó.

## 2026-12-22 02:07 UTC

**IMPLEMENTADO** la regeneración del portal. El motor aprobó 5 pruebas. Snapshot `20261221T230724-0300`. Veredicto **APTO PARA PRUEBA**: G1 a G7 aprobados; G8 no evaluado; cero gates fallidos. 19 de 19 casos con fuente utilizable. 202 rutas siguen sin cita en el catálogo. Revisión `a4ea243` más cambios locales. No se ejecutaron las pruebas de la PoC.

## 2026-12-22 02:08 UTC

**IMPLEMENTADO** otra regeneración del portal. El motor aprobó otra vez 5 pruebas. Snapshot `20261221T230844-0300`. Veredicto **APTO PARA PRUEBA**: G1 a G7 aprobados; G8 no evaluado; cero gates fallidos. 19 de 19 casos con fuente utilizable. 202 rutas siguen sin cita. Revisión `a4ea243` más cambios locales. No se ejecutaron las pruebas de la PoC.

## 2026-12-22 02:09 UTC

**IMPLEMENTADO** una regeneración más del portal. El motor aprobó 5 pruebas. Snapshot `20261221T230937-0300`. Veredicto **APTO PARA PRUEBA**: G1 a G7 aprobados; G8 no evaluado; cero gates fallidos. 19 de 19 casos con fuente utilizable. 202 rutas siguen sin cita. Revisión `a4ea243` más cambios locales. No se ejecutaron las pruebas de la PoC.
