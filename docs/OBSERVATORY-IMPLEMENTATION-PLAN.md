# Plan del observatorio

El observatorio corre en paralelo a la PoC. Este agente escribe en `observatory/`, en este plan, en `docs/architecture/OBSERVATORY-ARCHITECTURE.md` y agrega una fila a `docs/PROGRESS.md`. No modifica controles, pruebas ni configuración de la aplicación para mejorar un indicador.

## O0 — esta entrega

| Pieza | Estado |
| --- | --- |
| README, arquitectura y plan | Hechos |
| Catálogo con procedencia y reglas ejecutables | Hecho |
| Tablero, C4, flujos, casos, pilares, madurez, pruebas, ASVS, STRIDE, rendimiento, gates, API, auditoría, criptografía, suministro, ADR, trazabilidad, evidencias, historial, presentación e IA | Hechos sobre la información disponible |
| Prueba del motor | Ejecutada en esta sesión |
| Adaptador Surefire | Hecho. Lee el XML como datos y no ejecuta su texto |
| Adaptadores JaCoCo y CycloneDX | Pendientes: esta corrida no generó esos reportes |
| Serie histórica | Pendiente: no se fabricó |
| Aceptación humana de ADR-OBS-001 | Pendiente |

## O1 — cuando aparezcan reportes

Surefire quedó importado desde `backend/target/surefire-reports` el 2026-12-10 21:58 UTC-3. `mvn -B -ntp -f backend/pom.xml clean test` terminó con salida 0: 46 casos, 45 aprobados, 0 fallos, 0 errores y 1 omitido (`measuresPublicAndDelegatedContentOverHttps`, falta `UNIJUD_B08_RESULTS`). JaCoCo y CycloneDX siguen `NO_EJECUTADO`. La cifra narrativa de 43 se conserva como inconsistencia.

## O2 — revisión viva

Cada corte de la PoC debe actualizar el JSON del caso, la prueba y la evidencia, y correr `observatory:update`. Si el documento y el código discrepan, se agrega una inconsistencia. No se borra el estado anterior para que el tablero se vea mejor.

## Cierre del mandato

El portal ya se abre sin la PoC, muestra los siete casos y los nueve pilares, separa implementación de verificación y niega el veredicto global. No está terminado: faltan la atadura a un commit, la evaluación ASVS requisito a requisito, los escaneos y la validación humana.

## Navegación

Inicio en menos de un minuto, con cada cifra enlazada. Arquitectura por vistas C4, infraestructura y seguridad. Desde una ficha se salta a controles, pruebas y decisiones. La trazabilidad recorre el grafo en los dos sentidos. Presentación con flechas, Escape y alternancia ejecutivo/técnico. El modo ejecutivo no esconde riesgos ni el veredicto.
