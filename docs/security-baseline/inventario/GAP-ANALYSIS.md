# Brechas — línea base 1.0 frente a la PoC

Cada fila de [TRACEABILITY.csv](TRACEABILITY.csv) es una decisión D01–D202. Este texto agrupa el resultado. Implementación y verificación van separadas. Una evidencia histórica de UC-01 a UC-09 no se marca **VERIFICADO** para el destino.

Conteo de las 202 filas, calculado al generar el CSV:

| Estado | Implementación | Verificación |
|---|---|---|
| PENDIENTE | 188 | 189 |
| IMPLEMENTADO | 12 | — |
| VERIFICADO | — | 4 |
| BLOQUEADO | — | 7 |
| NO APLICABLE | 2 | 2 |

Los cuatro verificados son el umbral Shamir del laboratorio (D174), la red interna de ese compose (D180), la redacción de logs ya probada el 11-12 (D187) y el arranque separado del observatorio (D193). Ninguno acredita G02, G03 ni G04. Los siete bloqueados son escritura Transit de la aplicación principal y la recuperación coordinada (D160, D163, D171, D175–D178). D71 y D95 son las dos propuestas pendientes: no entran al DDL.

## Identidad y matriz (D100–D109)

El legado tiene un rol por usuario y el ámbito es el texto `tribunal_id`. La matriz aprobada tiene ocho roles y 39 permisos. `DOCUMENTO_EXPORTAR` está en cero para los ocho. `CAUSA_EXPORTAR` corresponde al Administrador sistema y al Tramitador, y no autoriza por sí solo la lectura.

Realineación decidida, todavía sin semillas nuevas:

- Ingresador crea la causa y los antecedentes iniciales, y la respuesta no concede lectura posterior.
- Tramitador crea, consulta y puede exportar la causa si hay permiso y ALLOW.
- Consultor lista, busca y ve. No crea. Deja atrás el alta de UC-08.
- Juez lee y modifica dentro de la política. No crea ni exporta. Deja atrás el alta de `LECTOR_RESERVADO`.
- Administrador sistema administra usuarios y puede exportar la causa sin listarla ni verla.
- Administrador seguridad administra políticas, roles y permisos, y no aprueba su propia solicitud.
- Administrador tribunal autoriza, revoca y reserva dentro de su ámbito, sin lectura judicial por administrar.
- Auditor consulta, exporta evidencias y verifica integridad. No lee el expediente.
- El rol Soporte no se siembra. UC-04 pasa a acceso excepcional (D117) otorgado por quien tiene `CAUSA_AUTORIZAR_ACCESO`.

## Administración (D110–D120)

`delegacion_causa` solo guarda `LECTURA_RESERVADA`, con vigencia y revocación. Eso no es Maker-Checker, ni publicación versionada de políticas, ni doble control de exportación. `crypto_activacion` sigue siendo el fence del laboratorio criptográfico.

## Motor (D121–D138)

`ReservedCaseAuthorization` evalúa cuatro acciones con la política `UC-06-v1`. El destino exige un núcleo puro, el algoritmo de D123 y los estados PERMIT, DENY, NOT_APPLICABLE e INDETERMINATE. Un DENY aplicable gana. Sin ALLOW no hay acceso. No hay `SECURITY_REVISION`. El PDP actual se reemplaza; no se parcha para imitar el algoritmo.

## Datos (D139–D158)

El diccionario de `docs/07-DATA-MODEL.md` es el alcance: 43 tablas de referencia en siete dominios. Los nombres de columna siguen siendo referencia hasta el DDL revisado. La responsabilidad de cada tabla sí entra en la PoC. `UNIJUD_APP` es la base central y el modelo nace vacío ahí. No hay ETL desde `causa_publica` ni `causa_restringida`. Las filas sintéticas se vuelven a sembrar. D156 mantiene la bitácora en `AUDIT_OWNER`, separada de `UNIJUD_APP`.

## Criptografía y recuperación (D159–D182)

Se reutilizan el cliente Transit, la AAD documental de ese vertical, el rewrap, el AppRole del laboratorio y la clave `unijud-reservados`. Sigue pendiente el cifrado de campos, el HMAC de búsqueda exacta, las claves por propósito y un DR medido. El sobre AES-KW de `documento_reservado` no se migra en caliente. Los documentos nuevos nacen en Transit. RPO de 15 minutos y RTO de 60 minutos no están medidos: G09 queda bloqueado hasta una copia aislada.

## Evidencia, gates y observatorio (D183–D202)

Los gates históricos G1–G8 conservan su identificador y su estado documental. G3 del observatorio evalúa UC-01 a UC-07 y queda calculado aprobado porque ModeloCasosTest pasó en Oracle UNIJUDPDB. UC-08 a UC-16 no cierran ese gate. G8 histórico sigue sin aceptación humana. Ese hecho no se reescribe.

Mapa de referencia, no de equivalencia:

- G1 histórico se acerca a G01 y no se relabela.
- G2 histórico es arquitectura de módulos, no la matriz de G02.
- G3 histórico es UC-01 a UC-07, no el Default Deny de G03.
- G4 histórico no cubre AAD de campo, HMAC ni rotación de G04.
- G5 histórico es suministro (ADR-012). G05 de la línea base es vulnerabilidades aplicables.
- G6 histórico no es la restauración aislada de G09.
- G7 histórico (rendimiento) no tiene gemelo en G01–G10.
- G8 histórico se acerca a una parte de G10 y sigue sin evaluar.
- G06, G07 y G08 de la línea base quedan **NOT_EVALUATED** con esta inspección.

La suite del paquete (`catalogos/pruebas.csv`, 133 escenarios, 24 E2E) sigue **NOT_EXECUTED**. No se pisan los SEC históricos.

## Qué se reutiliza, qué se reemplaza, qué se crea

- Reutilizar: sesión, TOTP, CSRF, posesión, cliente Transit, OpenBao 2.7.3, arranque separado, observatorio, patrón append-only.
- Reemplazar como camino de la aplicación: `ReservedCaseAuthorization`, perfiles V2/V4/V5, altas de UC-08 y UC-09, simulación con `soporte-demo`.
- Dejar intacto y fuera de la fuente nueva: tablas V1–V6, `evento_auditoria`, `delegacion_causa`, `documento_reservado`.
- Crear desde cero en `UNIJUD_APP`, con DDL Oracle revisado: el diccionario del documento 07. Si ese usuario no se puede vaciar, el mismo DDL nace en un PDB nuevo. Las candidatas `OPERACION_CRIPTOGRAFICA` y `RESPALDO_RECUPERACION` entran cuando el corte de rotación y de DR las necesite; el manifiesto DR puede seguir en evidencia JSON mientras ese registro alcance.
