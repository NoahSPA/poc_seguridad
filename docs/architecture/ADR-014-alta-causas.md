# ADR-014 · Alta de causa pública y reservada

**Estado:** Aprobado · 16 de diciembre de 2026.

Decisión de la PoC del 14 de diciembre de 2026. Amplía el catálogo sintético desde la interfaz. No sustituye UC-01 a UC-07.

## Política

`POST /api/v1/causas/publicas` exige sesión autenticada, CSRF y perfil judicial vigente `CONSULTA`. El cuerpo admite solo `rit` y `estado`. El estado queda limitado a `En tramitación` y `Terminada`. El servidor copia el tipo y el nombre del tribunal desde `CIVIL-01` o `LABORAL-01`. Un campo extra, incluido el tribunal, responde `400`.

`POST /api/v1/causas/reservadas` exige el perfil `LECTOR_RESERVADO`. El cuerpo admite solo `rit`. La clasificación queda fija en `RESERVADA` y el `tribunal_id` sale del perfil. El cliente no elige clasificación ni tribunal.

`causa_rit` reserva el RIT en la misma transacción judicial que la fila pública o restringida. Un RIT ya usado responde `409` vacío, sin indicar la otra clasificación. Si la bitácora no confirma `PUBLIC_CASE_CREATED` o `RESERVED_CASE_CREATED`, la transacción judicial se revierte y la API responde `503`. Las dos bases no comparten commit: el riesgo residual es un evento confirmado sin fila si el proceso cae en ese instante.

El alta reservada no escribe `documento_reservado`. La consulta de acceso puede autorizar la causa nueva y la descarga sigue en `404` mientras no exista sobre.

## Alcance

La pantalla autenticada agrega Alta pública para `consulta-demo` y Alta reservada para `lector-civil`. Los guards siguen siendo solo de experiencia. La instancia Oracle que ya estaba en marcha no aplica la migración `V6` hasta el próximo arranque.
