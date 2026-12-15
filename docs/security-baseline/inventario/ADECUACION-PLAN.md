# Plan de adecuación — corte al modelo 1.0

Este plan no ejecuta DDL. La fase 0 es el inventario de esta carpeta. Las fases siguientes esperan respaldo verificado y autorización antes de tocar un volumen Oracle.

## Decisiones ya cerradas

- El esquema Flyway V1–V6 y la bitácora mínima son legado. No se extienden.
- El destino es la línea base 1.0: ocho roles, 39 permisos, motor y diccionario de 43 tablas.
- Realineación de roles: Consultor no crea; alta en Ingresador y Tramitador; Juez no exporta; no hay Soporte. UC-04 se reescribe como acceso excepcional (D117).
- D71 y D95 no se implementan.
- Sesión, Transit, OpenBao, arranque y observatorio se conservan y se conectan al destino.
- `UNIJUD_APP` es la base central. El modelo 1.0 nace vacío en ese usuario.
- Los datos sintéticos se siembran de nuevo. No hay ETL desde `causa_publica`.
- Antes de borrar hace falta un respaldo verificable. Si el `UNIJUD_APP` central se puede vaciar, sus objetos legado se reemplazan por el DDL nuevo. Si no se puede borrar, se crea un PDB nuevo con un `UNIJUD_APP` vacío. No se purgan claves ni shares. `AUDIT_OWNER` no se vacía en este corte.

## Fase 0 — hecha en este corte documental

Paquete en `docs/security-baseline/`, con huellas comprobadas. Inventario, brechas, trazabilidad, este plan, riesgos y preguntas. El plan vivo solo gana un enlace. Las evidencias históricas no se reescriben.

## Fase 1 — esquema vacío en `UNIJUD_APP`

`UNIJUD_APP` es la base central. El 15-12-2026 el DDL de [ddl](../ddl/README.md) quedó aplicado en el PDB `UNIJUDPDB`, de forma aditiva y sin respaldo nuevo: 43 tablas en `UNIJUD_APP`, bitácora en `AUDIT_OWNER` y semilla cargada. Las ocho tablas Flyway V1–V6 del mismo usuario quedaron con prefijo `OLD_` y un sinónimo con el nombre anterior.

DDL revisado contra Oracle 19c a partir de `docs/07-DATA-MODEL.md`. No se ejecuta el ejemplo ilustrativo de ese documento tal cual. Seeds de catálogo: ocho roles, 39 permisos y la matriz exacta de `catalogos/matriz-roles-permisos.csv`, más tribunales y competencias sintéticos. La historia Flyway V1–V6 no se reutiliza como cadena del modelo nuevo.

Criterio: la aplicación del modelo solo ve tablas del diccionario 07 en el `UNIJUD_APP` destino. Ahí no quedan `causa_publica` ni `perfil_judicial`. La bitácora sigue en `AUDIT_OWNER`.

## Fase 2 — identidad realineada

Las cuentas sintéticas nuevas representan los ocho roles. La sesión, el TOTP y el CSRF actuales autentican contra `USUARIO`. `ConsultarPerfil` muestra solo permisos de la matriz. Las pruebas que exigen alta a `consulta-demo` o lectura de `soporte-demo` salen del camino de aceptación y quedan citadas como históricas.

## Fase 3 — motor

Núcleo PDP/PIP con pruebas sin Spring. El PEP de los endpoints nuevos deja de llamar a `ReservedCaseAuthorization`. Fail-closed si la revisión de seguridad no es coherente. Un DENY aplicable gana. Sin ALLOW no hay PERMIT.

## Fase 4 — vertical judicial

Alta por Ingresador o Tramitador. Consulta por Consultor, como proyección autorizada de una causa restringida (D61). Carátula y antecedentes cifrados. Reserva, ALLOW y DENY. Persona y participación versionadas. Documento en `DOCUMENTO_VERSION` con el Transit ya existente. `causa_publica` no vuelve a ser tabla de trabajo.

## Fase 5 — búsqueda y claves

Índices HMAC y claves por propósito después de probar esas operaciones en OpenBao 2.7.3. La clave `unijud-reservados` se conserva y se documenta como KEK documental. Las demás claves lógicas no se crean hasta la confirmación de [QUESTIONS.md](QUESTIONS.md) y una prueba de ACL. Sin búsqueda por fragmento sobre texto claro y sin fallback a texto plano.

## Fase 6 — auditoría nueva y recuperación

Eventos encadenados en el owner de auditoría nuevo. `evento_auditoria` no se altera. La recuperación se ensaya en una copia aislada. RPO 15 minutos y RTO 60 minutos se miden o G09 permanece **BLOQUEADO**. El legado no se restaura encima del destino. La reconciliación de revocaciones ocurre antes de declarar usable la copia.

## Fase 7 — observatorio

Series distintas para G1–G8 y para G01–G10. UC-04, UC-08 y UC-09 históricos no cuentan para G03 ni para G08 nuevos hasta tener pruebas vigentes. La suite de `catalogos/pruebas.csv` sigue **NOT_EXECUTED** hasta que una corrida real la mueva.

## Plazo

El viernes 18-12-2026 no alcanza para verificar las 43 tablas, la matriz completa y el DR. El informe de esa fecha describe el corte logrado y lo pendiente. El modelo no se recorta para obtener un verde del esquema legado.

## Hecho por cambio, cuando empiece la implementación

Decisión identificada, código revisable, migración recuperable si aplica, pruebas positivas y negativas ejecutadas, evidencia con commit y entorno, riesgo residual, observatorio alineado con el resultado real. Un bloqueo se informa. No se convierte en PASS.
