# Registro de progreso de UNIJUD

| 2026-12-17 15:57 | **VERIFICADO** | Revisión de vigencia del Observatorio: se corrigieron referencias a OpenAPI, capacidad 25/50, MEAS-ENCRYPT, vínculo de artefacto, estado G1/G3/G5 y notas de presentación. El árbol actual no está vinculado a un JAR único; se conserva el estado NO APTO. Tests del Observatorio: 5 aprobados; validate y build exitosos. | Repetir suite Maven completa y G5 sobre un corte congelado; revisión independiente y aceptación humana pendientes. |

| 2026-12-17 15:27 | **PARCIAL** | Ensayo de capacidad, fuera del cierre de G7. Consulta pública con 1, 10, 25 y 50 sesiones: la de 50 hizo dos lotes de 50 operaciones y 0 errores. El alta de grant respondió 503 y la reservada no se midió. [CSV](../evidence/g7/capacidad-50/ejecuciones.csv) | Repetir la reservada cuando el alta responda 201. |

| Fecha UTC | Estado | Trabajo y evidencia | Dependencia y siguiente acción |
| --- | --- | --- | --- |
| 2026-12-17 17:17 | **VERIFICADO** | MEAS-ENCRYPT local. `EnvelopeCryptoMeasurementTest` con Java 25.0.5.1 y Maven 3.9.16: 1 prueba, salida 0. Cifrado p95 12,636 ms en 1 MiB. [JSON](../evidence/g7/envelope-aes-gcm.json). Árbol `39addf5` con cambios locales. | No cubre Oracle, OpenBao ni HTTP. Falta revisión independiente. |
| 2026-12-17 15:34 | **VERIFICADO** | UC-18 y UC-19 contra Oracle aislado. `ModeloCasosTest#altaYBajaDeUsuario+crearRolConPermisosMarcados` con Java 25.0.5.1 y Maven 3.9.16 offline: 2 pruebas, 0 fallos, salida 0, fin 2026-12-17T15:34:09Z. El ingreso de prueba sincroniza la clave de arranque y al cierre devuelve los secretos de `.poc/docker-secrets/sistema`. | Falta revisión independiente y aceptación humana. |
| 2026-12-17 14:27 | **PARCIAL** | Matriz negativa de endpoints contra Docker. 81 filas: `401`, `403`, `404`, `409` y `503`, todas con cuerpo vacío en la denegación. `denyAll` de `/api/v1/no-catalogada` respondió `403`. El grant no se creó (`503`), así que expiración y revocación de grant no se ejecutaron. [Catálogo](security/NEGATIVE-TEST-CATALOG.md) | Repetir el grant cuando la bitácora confirme el alta. Falta revisión independiente. |
| 2026-12-17 14:20 | **VERIFICADO** | E2E UC-02 contra Docker/Oracle. Login `204`, acceso civil `200`, otro tribunal `403` vacío y sesión revocada `401`. Certificado TLS leído una vez, SHA-256 `9CA4B32DA5CC65AAFB9B74DDCDE694B779215E76447B328451CC32D0258E69A3`. [Evidencia](../evidence/authorization/DOCKER-ORACLE-READ-2026-12-17.md) | La suite Maven no se reejecutó. Falta revisión independiente, retención y aceptación humana. |
| 2026-12-17 03:05 | **BLOQUEADO** | La ficha UC-18 del Observatorio deja de citar solo el loopback de las 02:40Z. La suite de las 02:48:42Z ejecutó `ModeloCasosTest.altaYBajaDeUsuario` y recibió 401 donde esperaba 204. El caso sigue IMPLEMENTADO. | Volver a correr esa prueba cuando el ingreso de prueba responda 204. |
| 2026-12-17 02:48 | **BLOQUEADO** | `mvn -B -ntp -f backend/pom.xml test` con Temurin 25.0.5.1 y Maven 3.10.3 terminó en 2026-12-17T02:48:42Z, salida 1. Surefire: 141 casos, 70 aprobados, 12 fallos, 59 errores, 0 omitidos. Las integraciones siguen en `jdbc:h2` y Flyway usa `OracleDriver`. `ModeloCasosTest` recibió 401 en el ingreso. El XML se importó al Observatorio. No hay revisión independiente. | Separar el motor de prueba del driver Oracle, o apuntar esas clases al Oracle aislado, y volver a importar. |
| 2026-12-17 02:40 | **BLOQUEADO** | Se intentó ejecutar `ModeloCasosTest#altaYBajaDeUsuario` con Java 25 y Maven offline. Spring no pudo abrir el servidor embebido por `Permission denied: connect` en la conexión loopback; código 1. Se registró la evidencia sin modificar prueba ni datos. [Intento UC-18](../evidence/uc-18/EXECUTION-ATTEMPT-2026-12-17.md) | Repetir en el entorno Oracle aislado con loopback permitido; después enlazar el resultado verificable al Observatorio. |
| 2026-12-10 14:39 | **VERIFICADO** | Inspección documental inicial y huellas de fuentes. [Diagnóstico](discovery/PROJECT-ASSESSMENT.md) | Base para estructura inicial. |
| 2026-12-10 14:58 | **VERIFICADO** | Arranque público sintético previo al corte. JAR `99b265fcaf05ed7ad2afc47faebf7f76fe30bacff7e38c695b0add77531b0c10`. [Evidencia histórica](../evidence/uc-01/ARRANQUE-LOCAL.md) | SEC-002 pendiente en esa revisión. |
| 2026-12-10 15:02 | **VERIFICADO** | Reinspección de árbol, configuración, dependencias y diez skills. Dio origen al diagnóstico, modelo STRIDE, decisiones, backlog, matriz y gates que se publicaron antes de editar código. | Iniciar corte de identidad y probar SEC-002 con componentes reales. |
| 2026-12-10 15:14 | **VERIFICADO** | SEC-002 respondió `200` con la sesión válida. `401` anónimo y tras logout. Nueve pruebas aprobadas, más el flujo en Chrome por HTTPS. Revisión independiente de código con correcciones de CSRF y orden de la estrategia de sesión. JAR `8919de306f63a5a5506c69256a185ba0c41b5f07c85b502bc0e653e203afe346`. [Evidencia](../evidence/uc-01/SEC-002.md) | B02 sigue abierto por catálogo e inactividad. B03 requiere resolver DA-04/05 y diseñar autorización por objeto, tribunal y grant. |
| 2026-12-10 15:25 | **VERIFICADO** | UC-02 por rol y tribunal. SEC-003 `403`, SEC-004 `200` y SEC-005 `403`. Quince pruebas aprobadas y comprobación en Chrome por HTTPS. Revisión de precedencia de clasificación corregida y cubierta. JAR `1e98341427a667d2eb1440640dac14edea99856c86941c76521e0d61d30af5ad`. [Evidencia](../evidence/uc-02/SEC-003-004.md) | B03 sigue abierto por grants y concurrencia. B04/B05 condicionan la entrega de contenido. |
| 2026-12-10 16:19 | **VERIFICADO** | B04: SEC-017/018/019 y rotación de la PoC. Veinticuatro pruebas aprobadas, revisión independiente y descifrado autorizado comprobado con `204` vacío en Chrome por HTTPS. JAR `f4fca07b7cd58e6e7fdc2ad4ac9b943c9f9e5c70d75a675e3a7acb48b86852fe`. [Evidencia](../evidence/uc-03/SEC-017-019.md) | B05 y SEC-024 condicionan la entrega del documento. |
| 2026-12-10 16:39 | **VERIFICADO** | B05 para entregas y UC-07: SEC-022/023/024, privilegios de auditoría y reapertura del evento tras reiniciar la PoC. Treinta pruebas aprobadas y revisión independiente. JAR `34dc7ce50d66d3df8e1953202800f2fe49ae4e26cef920bdf397d2a9a9dd3c1b`. [Evidencia](../evidence/uc-07/SEC-022-024.md) | B03 conserva grants y su evento atómico. DA-08 conserva retención y dispositivo operativos. |

Para continuar, parte del [plan maestro](IMPLEMENTATION-PLAN.md), consulta los estados de la [matriz](security/ASVS-MATRIX.md) y registra el próximo cambio con comando, hash, resultados, bloqueos y siguiente acción. La aceptación final corresponde al equipo humano.

## 2026-12-17 02:48 UTC

**BLOQUEADO** el resultado de la suite Maven. Comando `mvn -B -ntp -f backend/pom.xml test`, Temurin 25.0.5.1, Maven 3.10.3, Windows. Inicio 2026-12-17T02:47:43Z, fin 2026-12-17T02:48:42Z, salida 1. Surefire contó 141 casos: 70 aprobados, 12 fallos, 59 errores y 0 omitidos. `PublicCaseIntegrationTest`, `AuditIntegrationTest` y `TlsProtocolTest` no cargan el contexto porque el driver Oracle rechaza `jdbc:h2`. `ModeloCasosTest` esperaba 204 en el ingreso y recibió 401. `EnvelopeCryptoTest` espera el mensaje de KEK temporal en memoria. El adaptador `observatory/scripts/import-surefire.mjs` escribió el XML en el catálogo. La matriz de cada SEC no se recalificó. Falta revisión independiente.

## 2026-12-16 22:50 UTC

**IMPLEMENTADO** el registro de eventos sobre `AUDITORIA_SEGURIDAD` y la salida de `unijud-audit-init` del arranque Docker. `delegacion_causa` y `revocacion_delegacion` siguen: el modelo 1.0 no tiene una tabla de delegación de causa. No se ejecutó DROP. `AuditIntegrationTest` con Java 25.0.5.1 y Maven 3.10.3 terminó en 2026-12-16T22:54:41Z con 30 pruebas, 1 omitida, 0 fallos y salida 0. No se reejecutó el arranque Docker. Falta revisión independiente.

## 2026-12-16 17:30 UTC

**IMPLEMENTADO** el alta y la baja de usuario para `admin-demo`. `POST /api/v1/modelo/usuarios` y `POST /api/v1/modelo/usuarios/baja`. UC-18 queda IMPLEMENTADO. `ModeloCasosTest.altaYBajaDeUsuario` no se ejecutó: esa prueba escribe en el Oracle de la PoC. La cuenta nueva no inicia sesión. Falta revisión independiente.

## 2026-12-16 17:15 UTC

**VERIFICADO** en el Oracle de la PoC el vaciado de las 15 causas que `ModeloCasosTest` cifró con su clave fija. Quedaron 0 causas. Tras reiniciar `unijud-app`, el alta de `tramitador-demo` respondió `201` para `C-250-2026`, `C-310-2026` y `O-410-2026`. Quedan 3 causas y 3 versiones, todas `version_clave=1`. El segundo y el tercer alta recorren los RIT ya guardados antes de insertar; ambos respondieron `201`, así que la KEK del proceso los abre. Falta revisión independiente.

## 2026-12-16 16:00 UTC

**IMPLEMENTADO** el ingreso con clave y TOTP obligatorios para las diez cuentas. `DemoIdentity` rechaza el arranque si falta cualquiera. Se crearon los archivos de `seguridad-demo`, `tribunal-demo`, `ingresador-demo` y `tramitador-demo`. `DemoIdentityTest` con Java 25.0.5.1 y Maven 3.10.3 terminó en 2026-12-16T15:56:20Z con 3 pruebas, 0 fallos y salida 0. La suite completa y el contenedor en ejecución no se reejecutaron. Falta revisión independiente.

## 2026-12-16 15:50 UTC

**IMPLEMENTADO** el listado de cuentas sintéticas en Levantamiento. La guía y `observatory/data/guides.json` copian clave y semilla TOTP de `.poc/docker-secrets/sistema/` para `consulta-demo`, `lector-civil`, `lector-laboral`, `auditor-demo`, `admin-demo` y `soporte-demo`. `seguridad-demo`, `tribunal-demo`, `ingresador-demo` y `tramitador-demo` siguen sin archivo de secreto. El arranque de la PoC no se reejecutó. Falta revisión independiente.

## 2026-12-16 13:00 UTC

**IMPLEMENTADO** el gobierno del modelo sobre el DDL versionado de `UNIJUD_APP`. `node --test scripts/data-governance/governance.test.mjs` aprobó 9 pruebas. `node scripts/data-governance/cli.mjs validate` y `seed` salieron 0. El inventario parseado dio 43 tablas. Oracle no se consultó: el modelo desplegado queda `NO_VERIFICADO`. No hay revisión independiente.

## 2026-12-16 12:30 UTC

**IMPLEMENTADO** el listener Oracle del Compose principal publicado en todas las interfaces del host, puerto `1521`, servicio `UNIJUDPDB`. El arranque reconoce `0.0.0.0` además de `127.0.0.1`. La aplicación local sigue usando `127.0.0.1`. Queda abierto a la red privada mientras exista la regla de firewall. No hay revisión independiente.

## 2026-12-15 20:40 UTC

**VERIFICADO** UC-17 en el navegador. `ng serve` en `http://127.0.0.1:4211` contra `https://127.0.0.1:8443`. Tras **Cerrar sesión** la pantalla mostró `204`, `localStorage` y `sessionStorage` quedaron en 0, la cookie legible desapareció y `GET /api/v1/sesion` respondió `401`. Los `main.js` de 4200 y 8443 todavía no incluyen ese borrado. [Evidencia](../evidence/uc-17/CIERRE-NAVEGADOR.md). No hay revisión independiente.

## 2026-12-15 20:27 UTC

**VERIFICADO** SEC-036 y SEC-037 en Oracle `UNIJUDPDB`, perfil `oracle`, Java 25.0.5.1, Maven 3.10.3. `ModeloCasosTest` ejecutó dos pruebas, cero fallos, salida 0, fin 2026-12-15T20:27:54Z. SEC-014 quedó cubierto en esa misma base por `mutacionSinCsrfQuedaDenegada`. SEC-031 sigue en la prueba H2 de revocación concurrente; no se movió porque usa el fixture histórico de grants. El `503` sin bitácora no se reejecutó. No hay revisión independiente.

## 2026-12-15 19:33 UTC

**IMPLEMENTADO** UC-17. El cierre de sesión vacía localStorage y sessionStorage y vence las cookies que el script puede leer. La cookie HttpOnly la sigue borrando el logout del servidor. Sin prueba de navegador. El caso no es obligatorio para G3.

## 2026-12-15 19:25 UTC

**IMPLEMENTADO** ayuda de ejercicios en el panel Explicación. Cada ítem del menú muestra un caso positivo y uno negativo. Sin prueba de navegador en este corte.

## 2026-12-15 19:20 UTC

Auditoría independiente de lectura. Dictamen **APROBACIÓN CONDICIONADA**, confianza media. Hallazgos altos abiertos SEC-2001, SEC-2002, SEC-2003, SEC-2005 y SEC-3001. SEC-2004 bloqueado. No se reejecutó SEC-001 a SEC-035 ni `ModeloCasosTest`. Informes en `docs/auditoria-seguridad/`. Vista `#/dictamen` del observatorio lee `docs/auditoria-seguridad/data/`.

## 2026-12-15 18:45 UTC

UC-08 a UC-16 quedan VERIFICADO. `ModeloCasosTest` en Oracle `UNIJUDPDB`: 8 pruebas, 0 fallos, fin 2026-12-15T18:45:00Z. UC-08 y UC-09 se ejercitaron por las rutas históricas. UC-10 a UC-16, por `/api/v1/modelo`. No hay revisión independiente. G8 sigue sin aceptación humana.

## 2026-12-15 18:41 UTC

G3 lista cada caso del catálogo en su propia fila. Un caso nuevo aparece al agregarlo a `use-cases.json`. Solo los obligatorios cierran el gate. La imagen del observatorio se republicó a las 15:41 hora local.

## 2026-12-15 18:35 UTC

G3 queda calculado **APROBADO**: UC-01 a UC-07 pasan a VERIFICADO porque ModeloCasosTest terminó en Oracle con 7 pruebas y 0 fallos. UC-08 a UC-16 no entran en el gate. El veredicto del observatorio queda **APTO PARA PRUEBA**. G8 sigue sin aceptación humana. `node --test tests/rules.test.mjs`, `node scripts/validate.mjs` y `node scripts/build.mjs` se ejecutan en este corte.

## 2026-12-15 18:31 UTC

ModeloCasosTest corre contra Oracle `127.0.0.1:1521/UNIJUDPDB`, perfil oracle, Flyway apagado en la prueba. Resultado: 7 pruebas, 0 fallos, 2026-12-15T18:31:18Z. La bitácora de esa corrida usa AUDIT_WRITER en la misma PDB. G3 sigue FALLIDO: los casos quedan IMPLEMENTADO. No hay revisión independiente.

## 2026-12-15 18:22 UTC

G3 del observatorio queda acotado a UC-01–UC-07. El cálculo sigue **FALLIDO** porque esos siete están IMPLEMENTADO. UC-08 a UC-16 no lo cierran. `node --test observatory/tests/rules.test.mjs` y `node scripts/validate.mjs` se ejecutan en este corte. No se declara el gate verificado.

## 2026-12-15 18:16 UTC

**IMPLEMENTADO** el apuntado de la pantalla, el perfil y el catálogo al modelo 1.0. La interfaz llama `/api/v1/modelo` para consulta, alta, modificación, reserva, levantamiento, documentos, autorización, simulación, reglas, roles y permisos. `GET /api/v1/perfil` lee `USUARIO_ROL` y `ROL_PERMISO` cuando la tabla `usuario` existe. Las rutas históricas de causa pública, reservada y delegación siguen montadas para la suite anterior. El arranque no se reejecutó. Ningún gate queda VERIFICADO.

## 2026-12-15 17:57 UTC

**IMPLEMENTADO** el corte de casos sobre el modelo 1.0 en `/api/v1/modelo`. La sesión, el TOTP, el CSRF y el cliente Transit no se rehicieron. El permiso judicial se lee en cada request desde `USUARIO`, `USUARIO_ROL` y `ROL_PERMISO`. Las rutas históricas siguen sobre los sinónimos `OLD_*`; UC-08 y UC-09 conservan su evidencia anterior y dejan de ser la aceptación de este modelo. `DOCUMENTO_EXPORTAR` sigue sin asignación. D71 y D95 no entraron. El DDL nuevo no se movió al classpath de Flyway.

La aceptación nueva cubre consulta, alta, acceso por tribunal, vigencia y logout, modificación de causa, documento cifrado y su modificación, reserva y levantamiento, autorización y revocación, simulación que no salta un DENY, consulta de reglas, asignación y cierre de rol, asignación de permiso, y borrador de política. La pesquisa sigue en la bitácora que la aplicación ya escribe; solo el Auditor con `AUDITORIA_CONSULTAR` la consulta. El documento de este corte se cifra con el sobre local ya existente y la clave de catálogo `unijud-reservados`. Esta corrida no invocó Transit.

Comando, desde la raíz, con Temurin 25.0.5.1 y Maven 3.10.3: `mvn -B -ntp -f backend/pom.xml "-Dtest=ModeloCasosTest,ModuleBoundariesTest,PublicCaseIntegrationTest,AuditIntegrationTest" test`. Terminó a las 17:54:57 UTC con salida 0: 80 pruebas, 0 fallos y 1 omitida. HEAD `aafc1992050e` con cambios locales sin commit. Perfil de esa suite: H2 en memoria. No hubo revisión independiente. Ningún gate queda VERIFICADO.

En `UNIJUDPDB` del contenedor `unijud-oracle`, `sqlplus -s -L / as sysdba` con `CURRENT_SCHEMA = UNIJUD_APP` aplicó [05-cuentas-sinteticas.sql](security-baseline/ddl/05-cuentas-sinteticas.sql). Salida del diccionario: `CUENTAS_POC=9`, `ROLES_ABIERTOS=9`, `TRIBUNALES_ABIERTOS=6`. El script no contiene claves. El arranque de la aplicación no se reejecutó. La guía nombra las cuatro cuentas opcionales y sus propiedades, sin valores.

## 2026-12-15 17:12 UTC

Renombre de las ocho tablas Flyway V1–V6 en `UNIJUD_APP`, PDB `UNIJUDPDB`, contenedor `unijud-oracle`. Comando: `sqlplus -s -L` dentro del contenedor, servicio `localhost:1521/UNIJUDPDB`, `WHENEVER SQLERROR EXIT FAILURE`. La credencial no se imprimió. `ALTER TABLE ... RENAME TO old_*` como `UNIJUD_APP`. `CREATE SYNONYM` como `UNIJUD_APP` devolvió `ORA-01031`; los ocho sinónimos los creó `SYS` en el esquema `UNIJUD_APP`, sin otorgar `CREATE SYNONYM`. No hubo `DROP` ni `TRUNCATE`. El modelo 1.0, `flyway_schema_history`, `AUDIT_OWNER` y OpenBao no se tocaron. Script: [04-renombrar-legado.sql](security-baseline/ddl/04-renombrar-legado.sql).

Diccionario: `OLD_CAUSA_PUBLICA`, `OLD_CAUSA_RESTRINGIDA`, `OLD_CAUSA_RIT`, `OLD_PERFIL_JUDICIAL`, `OLD_PERFIL_AUDITOR`, `OLD_PERFIL_SIMULACION`, `OLD_DISPOSITIVO_AUDITORIA_SINTETICO` y `OLD_DOCUMENTO_RESERVADO`. Cero de esos nombres queda como tabla. Cada sinónimo resuelve a su tabla `OLD_`. `SELECT` por el nombre anterior y por `OLD_` devuelve el mismo conteo (`causa_publica` 4). Siguen 43 tablas del modelo y `flyway_schema_history`. Cero objetos `INVALID` en `UNIJUD_APP`. Ningún gate queda VERIFICADO.

## 2026-12-15 16:19 UTC

Reanudación aditiva del DDL del modelo 1.0 en el PDB `UNIJUDPDB` del contenedor `unijud-oracle`. Comando: `sqlplus -s -L` dentro del contenedor, servicio `localhost:1521/UNIJUDPDB`, usuario `UNIJUD_APP`, `WHENEVER SQLERROR EXIT FAILURE`. La credencial no se imprimió. El puerto publicado en el host es `127.0.0.1:11521`. No se reejecutó `01-unijud-app.sql` completo. El tramo enviado empieza en `CREATE TABLE causa_persona` y termina en `operacion_criptografica`. `CREATE TABLE respaldo_recuperacion` no se envió: el diccionario ya tenía esa tabla, con las mismas columnas y el check `CK_RR_ESTADO`. No hubo `DROP` ni `TRUNCATE`. `02-audit-owner.sql` no se repitió.

Resultado del cliente: salida 0 en el tramo de `01` y salida 0 en `03-seed-catalogo.sql` (`WHENEVER SQLERROR EXIT FAILURE ROLLBACK` y `COMMIT`). Ningún ORA en esta reanudación. HEAD `e2425a8` con cambios locales sin commit. Ningún gate queda VERIFICADO.

Diccionario, no el log del cliente: 43 tablas del modelo en `UNIJUD_APP`, incluida `SECURITY_REVISION`. `CAUSA_PUBLICA` y `PERFIL_JUDICIAL` siguen. En `AUDIT_OWNER`, `AUDITORIA_SEGURIDAD` y `AUDITORIA_DECISION_REGLA` están `VALID`; `TRG_AUD_APPEND_ONLY` y `TRG_ADR_APPEND_ONLY` están `VALID` y `ENABLED`; `AUDIT_WRITER` tiene `INSERT` y `AUDIT_READER` tiene `SELECT` sobre ambas. Conteos en `UNIJUD_APP`: 8 `ROL`, 39 `PERMISO`, 75 `ROL_PERMISO`, 1 permiso `DOCUMENTO_EXPORTAR` con 0 filas en `ROL_PERMISO`, 1 fila en `SECURITY_REVISION` (`GENESIS`, generación 1, revisión 0). Cero objetos `INVALID` en `UNIJUD_APP`. `CRYPTOPDB` y OpenBao no se tocaron. El DDL sigue fuera del classpath de Flyway.

## 2026-12-14 16:00 UTC

**IMPLEMENTADO** Java 25 y los cortes `features`/`shareds` dentro del monolito. [ADR-015](architecture/ADR-015-cortes-verticales.md) cierra DA-03 para la PoC. `mvn -B -ntp -f backend/pom.xml test` con Temurin 25.0.5.1 terminó a las 16:00:52 UTC: 88 pruebas, 0 fallos, 0 errores y 1 omitida (`measuresPublicAndDelegatedContentOverHttps` sin `UNIJUD_B08_RESULTS`). `npm run build` terminó a las 15:58:12 UTC. No se abrió el navegador: no había servidor en `127.0.0.1:8443`. La imagen no se reconstruyó y G5 anterior no cubre este JDK. Falta revisión independiente. El plan maestro registra el corte como B10. Siguiente acción: recorrido en `8443`, imagen y G5, y después el ensayo de B09. [Evidencia](../evidence/discovery/ARQUETIPOS-2026-12-14.md) · [Plan](IMPLEMENTATION-PLAN.md)

## 2026-12-14 14:38 UTC

**IMPLEMENTADO** UC-08 y UC-09. La interfaz agrega Alta pública y Alta reservada. El servidor asigna tribunal y clasificación, exige CSRF y confirma `PUBLIC_CASE_CREATED` o `RESERVED_CASE_CREATED` antes de dejar la fila. Pasaron las pruebas nuevas de `PublicCaseIntegrationTest` y `AuditIntegrationTest`, el perfil y `ModuleBoundariesTest`. El build Angular con Node 24.24.0 terminó en `frontend/dist/unijud`. La instancia Oracle de `127.0.0.1:8443` no se reinició: sigue en Flyway 5 y con el JAR anterior. Falta revisión independiente. [Evidencia](../evidence/uc-08/SEC-036-037.md)

## 2026-12-14 12:32 UTC

**IMPLEMENTADO** el panel de cuenta al iniciar sesión. `GET /api/v1/perfil` resuelve en el servidor el usuario, el rol, el tribunal, el propósito y la tabla de permisos. Pasaron `profileDescribesOnlyTheServerAccount` y `profileFailsClosedWhenTheCatalogIsUnavailable` en `PublicCaseIntegrationTest`. El front compiló con Node 24.24.0. La pantalla autenticada no se abrió en el navegador: el certificado temporal de `127.0.0.1:8444` no es de confianza y el puerto `8443` ya estaba ocupado. Falta revisión independiente.

## 2026-12-14 01:45 UTC

**APTO PARA PRUEBA**. El veredicto del observatorio deja de exigir la aceptación humana. G1 a G7 siguen aprobados y el manual cubre el arranque para otra persona. G8 permanece sin evaluar. No se levantó la PoC en este corte.

## 2026-12-10 17:08 UTC

B03, UC-05 y UC-06 verificados en la PoC. SEC-008/009/010, concurrencia y rollback de auditoría aprobados. JAR 271e122b448295e7a92a96503fc16effe1b39ee3268d57e5f07d16a9d3440066. [Evidencia](../evidence/uc-06/SEC-008-010.md). Quedan pendientes el reinicio completo con grants y la revocación administrativa de sesiones.

## 2026-12-10 17:13 UTC

UC-04 verificado con SEC-020 y SEC-021. 38 pruebas aprobadas y revisión independiente. [Evidencia](../evidence/uc-04/SEC-020-021.md). Pendiente prueba de posesión de B06.

## 2026-12-10 17:16 UTC

**VERIFICADO** el arranque con Docker Compose y el build Linux amd64. Pasaron 38 pruebas. Por HTTPS se verificaron los flujos sintéticos y la conservación de auditoría y delegaciones tras reiniciar `app`. El runtime de solo lectura requirió secretos por archivo, montados por servicio. Pendiente revisión independiente de este corte. [Comandos, huellas y resultados](../evidence/docker/ARRANQUE.md)

## 2026-12-10 17:19 UTC

**B06 VERIFICADO EN POC**. SEC-025 y SEC-027 aprobados en un build de 40 pruebas. La revisión independiente identificó la ruta de verificación del sobre y se incluyó en el límite con su prueba de saturación. JAR `04f9be268929b138e8ea3a2a8f28a12447411f43c0627bf53eb3dcfd70c2d938`. Quedan pendientes SEC-035 y las decisiones de identidad y límites para el entorno compartido. [Evidencia](../evidence/b06/SEC-025-027.md)

## 2026-12-10 17:45 UTC

**B08 · Medición y SEC-035 verificados**. Ejecutadas 640 operaciones HTTPS en dos corridas con 1 y 10 sesiones sintéticas. La suite reproducible aprobó 42 pruebas, incluidas las dos fallas aisladas de permisos y su recuperación. G7 sigue abierto por latencia de autorización y auditoría y falta de medición con adjunto de 1 MB. La revisión independiente condujo a aislar la configuración del benchmark y separar sus resultados por corrida. [Informe](../evidence/b08/PERFORMANCE-REPORT.md) · [SEC-035 y huella del JAR](../evidence/b08/SEC-035.md)

## 2026-12-10 19:00 UTC

**G7 VERIFICADO EN POC**. La línea base de 1 MiB reprodujo los picos y las dos corridas con pool del escritor cumplieron los objetivos con 1 y 10 sesiones. Se correlacionaron 320 entregas sobre 640 operaciones posteriores al cambio. La suite aprobó 43 pruebas y se revisaron de forma independiente la atomicidad y la siembra del fixture. JAR `b2e88b85ee9110d51218b3c5fc16cd4a354015d09c5b677bb7956ecd8840c374`. Ampliación a 25 y 50 sesiones pendiente como ensayo de capacidad. [Datos y reproducción](../evidence/g7/PERFORMANCE-REPORT.md)

## 2026-12-10 22:17 UTC

**G6 VERIFICADO EN POC**. Pasaron 45 pruebas, incluidas la falla simulada del proveedor local durante el login y la indisponibilidad controlada del almacén documental H2. Se verificaron bloqueo, recuperación y auditoría de las entregas ordinaria y excepcional. La documentación conserva el alcance de las sesiones ya autenticadas y la evidencia previa de reinicio, KEK, auditoría y permisos. [Evidencia, reproducción y huellas](../evidence/g6/RESILIENCIA.md)

## 2026-12-10 22:26 UTC

**G5 VERIFICADO EN LA COPIA LOCAL**. Cuatro SBOM CycloneDX, OSV sin avisos sobre 498 coordenadas, Gitleaks con control positivo y cero coincidencias en el árbol y el JAR, y dos advertencias SAST revisadas como falsos positivos. Quedan pendientes historial Git, paquetes base de imagen y CI. [Comandos, resultados y alcance](../evidence/g5/G5-SUMINISTRO.md)

## 2026-12-10 22:39 UTC

**G5 BLOQUEADO PARA ACEPTACIÓN**. Trivy inventarió Ubuntu 24.04 de la imagen final y registró tres incidencias altas del mismo CVE en glibc. OSV verificó 691 coordenadas con 40 avisos de plugins y el evaluador local rechazó el corte. El workflow de GitHub Actions quedó implementado y validado estáticamente. Se probó Gitleaks histórico con un repositorio descartable; no se encontró clon Git del proyecto. Quedan pendientes remediación, historial real y ejecución en CI remota. [Evidencia ampliada](../evidence/g5/G5-AMPLIACION.md)

## 2026-12-10 23:03 UTC

**G5 · Remediación del alcance solicitado verificada**. Glibc parcheada y cero avisos altos o críticos en Trivy. OSV no encontró avisos en las dependencias de los plugins activos. La imagen y Maven local aprobaron 45 pruebas cada uno y Gitleaks no detectó coincidencias. El gate integral permanece bloqueado por plugins fuera de `clean verify` e historial; también queda pendiente Plexus en la distribución Maven. [Evidencia y reproducción](../evidence/g5/G5-REMEDIACION.md)

## 2026-12-10 23:15 UTC

**G5 · Maven 3.9.16 y Plexus Utils 3.6.1 verificados**. Los 52 JAR de Windows y del constructor Linux coinciden por SHA-256. Se corrigieron `install`, `deploy`, BeanUtils y jsoup en Site. El nuevo build y los escaneos dejaron dos avisos altos de Jetty en Site y uno de Guava en Maven. Quedan además historial Git real y ejecución remota de CI. [Evidencia ampliada](../evidence/g5/G5-TOOLCHAIN.md)

## 2026-12-10 19:01 UTC

**VERIFICADA** la revisión independiente de Docker y la actualización a Flyway 13.13.0 con H2 2.4.240. El arranque en `desktop-linux` requiere acceso válido a la bitácora y termina con error si falta el archivo de una bitácora inicializada. Se aplicaron cinco migraciones sin la advertencia y se recuperaron eventos del volumen existente y tras reiniciar. Maven aprobó 43 casos y omitió el benchmark condicionado. [Hallazgos, comandos y huellas](../evidence/docker/REVISION.md)

## 2026-12-10 19:20 UTC

**IMPLEMENTADO** el Compose aislado de Oracle 19c en `docker/compose/oracle.yaml`. La aplicación sigue en H2. El listener queda en `127.0.0.1:1521`, la clave sintética en `.poc/docker-secrets/ORACLE_PASSWORD` y el volumen fuera del proyecto `unijud-poc`. [Operación](../docker/README.md)

## 2026-12-10 23:32 UTC

**IMPLEMENTADA** la migración de runtime a Oracle 19c: perfil Spring `oracle`, Flyway en `db/migration-oracle`, bitácora en `AUDIT_OWNER` vía `POC_AUDIT_JDBC_URL`, Compose unificado con servicio `oracle` y secretos `ORACLE_JUDICIAL_PASSWORD` / `POC_KEK_V1`. Las pruebas Maven siguen en perfil `h2` (46 casos, 0 fallos). Pendiente: verificación E2E en Docker con imagen Oracle autorizada. [ADR-009](architecture/ADR-009-oracle-runtime.md)

## 2026-12-10 20:11 UTC

**VERIFICADO** el arranque de `poc-oracle19c` con `container-registry.oracle.com/database/enterprise:19.3.0.0` (`sha256:2df7530ac81566f8659e13d41fda029e5c08a983147e5b372b173476a74ab62e`). La creación terminó con `DATABASE IS READY TO USE` y el contenedor quedó `healthy`. El listener tiene la instancia `UNIJUD` en `READY` y el servicio `unijudpdb`. La aplicación no usa esta base.

## 2026-12-10 16:55 UTC-3

**IMPLEMENTADO** el primer portal del observatorio en `observatory/`. Es estático, no arranca la PoC y calcula gates y madurez desde el catálogo. `node --test observatory/tests/rules.test.mjs` aprobó la prueba del motor. El veredicto calculado queda **NO APTO**: G3 fallido, G5 y otros gates sin evidencia, G7 aprobado solo para el alcance publicado de 1 y 10 sesiones. No hay commit: el directorio no es un repositorio Git. [Arquitectura](architecture/OBSERVATORY-ARCHITECTURE.md) · [Plan](OBSERVATORY-IMPLEMENTATION-PLAN.md)

## 2026-12-10 17:26 UTC-3

**IMPLEMENTADO** Tailwind CSS 4.3.5, Lucide 1.89.0 y Apache ECharts 6.1.0 en el observatorio. El build compila el CSS y copia los scripts a `dist/vendor`. El navegador no usa CDN. Los gráficos usan solo recuentos y p95 declarados o extraídos. La prueba del motor se volvió a aprobar antes de este ajuste visual. Veredicto sigue **NO APTO**. No se reejecutó la PoC.

## 2026-12-10 21:58 UTC-3

**EJECUTADA** la suite Maven de la PoC e **IMPORTADO** su XML en el observatorio. Comando: `mvn -B -ntp -f backend/pom.xml clean test`, perfil `h2`, Temurin 21.0.13.1+2, Maven 3.10.3, Windows. Inicio 21:56:46 UTC-3, fin 21:58:14 UTC-3, salida 0. Surefire: 46 casos, 45 aprobados, 0 fallos, 0 errores, 1 omitido. El omitido es `AuditIntegrationTest#measuresPublicAndDelegatedContentOverHttps` porque no existe `UNIJUD_B08_RESULTS`. Diecinueve SEC quedan atados por el prefijo del método. SEC-014, SEC-028, SEC-031, SEC-032, SEC-033 y SEC-034 siguen verificados solo por documento. JaCoCo y CycloneDX no se generaron. El veredicto del portal no se recalifica por este conteo. [Plan del observatorio](OBSERVATORY-IMPLEMENTATION-PLAN.md)

## 2026-12-10 22:06 UTC-3

**ACTUALIZADO** el reloj del observatorio a UTC-3 fijo. Los instantes del catálogo, del historial y de la corrida Surefire quedaron en `-03:00`. El mismo instante se conserva: 00:58:14 UTC pasa a 21:58:14 UTC-3 del 10 de diciembre. Las regeneraciones nuevas usan ese desplazamiento. El veredicto sigue **NO APTO**.

## 2026-12-10 22:14 UTC-3

**IMPLEMENTADO** el acceso desde la pantalla Angular a los flujos de la API: consulta pública, acceso reservado, verificación del sobre, descarga con firma Ed25519, delegación, revocación, simulación, grant excepcional y pesquisa. La clave privada permanece en memoria y se descarta al cerrar sesión. El build `npm run build` con Node 24.24.0 terminó en `frontend/dist/unijud`. En `http://127.0.0.1:4181` se recorrieron esas acciones contra un respondedor local de un solo uso, no contra la PoC de `https://127.0.0.1:8443`. Ese recorrido no verifica los controles del servidor. La UI entra al JAR en el próximo empaquetado.

## 2026-12-10 22:43 UTC-3

**VERIFICADO EN POC** el cierre de los casos que faltaban para G3 y para la matriz SEC de G4. `mvn -B -ntp -f backend/pom.xml test` terminó con salida 0: 55 casos, 54 aprobados, 0 fallos, 0 errores y 1 omitido. La primera pasada falló `sec009` porque el salto de 30 minutos vencía la inactividad; se renovó la actividad dentro de los 15 minutos y la segunda pasada aprobó. UC-01 a UC-07 quedan declarados verificados para los criterios de la PoC. G3 queda **APROBADO**. G4 sigue **NO EVALUADO**: los requisitos ASVS exactos no se evaluaron y no hay reporte de escaneo importado. No hay revisión independiente. [Evidencia](../evidence/g4/SEC-006-030.md)

## 2026-12-11 12:41 UTC

Se verificó el historial del commit inicial publicado con cero hallazgos de Gitleaks. El primer workflow G5 falló en el build Docker por la ausencia de una plantilla que usa SEC-026. El Observatorio incorpora los SBOM, los escaneos locales, el historial y el resultado remoto. El gate integral G5 sigue fallido por el resultado de CI y los avisos altos del toolchain. [Publicación y verificación](../evidence/g5/G5-PUBLICACION.md)

## 2026-12-11 13:15 UTC

**SEC-026 VERIFICADO EN DOCKER**. El build local y el remoto aprobaron 54 pruebas y omitieron el benchmark condicionado. G5 completó los inventarios y los escaneos. El evaluador rechazó dos avisos altos de Jetty en Maven Site y una advertencia Semgrep en aprovisionamiento Oracle. Se actualizaron la evidencia y el Observatorio. [Ejecución y resultados](../evidence/g5/G5-SEC026.md)

## 2026-12-11 13:40 UTC

**IMPLEMENTADO** el segundo factor TOTP en `POST /api/v1/sesion`. `mvn -B -ntp -f backend/pom.xml test` con Java 21.0.13.1 terminó con salida 0: 58 pruebas, 0 fallos, 0 errores y 1 omitida. Contra el JAR en `https://127.0.0.1:8444`, la clave sola y un código incorrecto respondieron `401`, el código vigente `204` y la repetición de ese código `401`. El navegador de verificación no pasó el certificado autofirmado, así que el clic en el formulario no quedó comprobado. El IdP institucional sigue pendiente. No hay revisión independiente. [ADR-010](architecture/ADR-010-mfa-totp.md)

## 2026-12-11 14:15 UTC

El segundo factor sigue siendo TOTP local. Microsoft Authenticator entra como cliente en «Otra cuenta», con el secreto sintético ya cargado, SHA1, 6 dígitos y 30 segundos. No hay alta en Microsoft Entra ni cambio del `POST /api/v1/sesion`. El aviso de la pantalla queda en el fuente; el JAR en ejecución no se reinició.

## 2026-12-11 14:12 UTC

**CORREGIDO** el ingreso por pantalla. El campo Código exigía 6 dígitos con validación nativa del navegador, así que pegar el secreto Base32 no enviaba el formulario y no mostraba el aviso. El formulario ahora usa la validación de Angular y dice que el código no es el secreto. `npm run build` con Node 24.24.0 y `mvn -B -ntp -DskipTests -f backend/pom.xml package` empaquetaron el estático. La suite Java no se reejecutó. En `https://127.0.0.1:8443` Chrome mostró el aviso al ingresar letras y `Respuesta 401` con un código de seis ceros. Un `POST` con el código vigente de `consulta-demo` respondió `204` y la sesión siguiente `204`. El certificado TLS se regeneró en este arranque.

## 2026-12-11 13:42 UTC

**G1 VERIFICADO** en Windows x64 con H2 sobre `43c74b8` y el ajuste del lanzador. Dos instalaciones limpias produjeron el mismo JAR, cada una con 54 pruebas aprobadas y el benchmark condicionado omitido. El bloque de arranque corrigió la selección de perfil y pasó UC-01 por TLS 1.3. El siguiente paso para la ruta Docker es verificar la integración E2E con Oracle en el entorno aislado. La revisión independiente queda pendiente. [Evidencia G1](../evidence/g1/BUILD-ARRANQUE.md)

## 2026-12-11 15:06 UTC

El arranque Docker completo nombra tres contenedores: `unijud-oracle`, `unijud-audit-init` y `unijud-app`. `.\docker\scripts\start.ps1` explica el orden y, al terminar, la entrada de `consulta-demo`. La pantalla sigue dentro de `unijud-app`. Esta nota no ejecuta el arranque con Oracle.

## 2026-12-11 14:51 UTC

**G2 VERIFICADO EN POC**. `mvn -B -ntp -f backend/pom.xml test` terminó con salida 0: 72 pruebas, 0 fallos, 0 errores y 1 omitida. Catorce comprueban los límites de `ModuleBoundariesTest`. El árbol parte de `43c74b8` y conserva cambios locales sin commit. La aprobación formal del equipo, la revisión independiente y la integración E2E con Oracle siguen pendientes. ArchUnit 1.5.1 no está en el SBOM anterior. [Evidencia](../evidence/g2/ARQUITECTURA.md) · [ADR-011](architecture/ADR-011-limites-de-modulos.md)

## 2026-12-11 15:14 UTC

**IMPLEMENTADO** el primer corte de la guía rápida de levantamiento. La narración está en `docs/operations/GUIA-RAPIDA.md` y la misma secuencia en el observatorio, sección Levantamiento. La skill `$unijud-guia-rapida` queda para actualizar ambas cuando cambie el arranque. `node scripts/validate.mjs` y `node --test tests/rules.test.mjs` en `observatory/` terminaron bien. No se arrancó la PoC ni hay revisión independiente. G8 sigue en progreso.

## 2026-12-11 15:32 UTC

**G4 VERIFICADO EN POC** para la matriz SEC, el inventario HTTP y los 17 identificadores ASVS 5.0.0 exactos. `mvn -B -ntp -f backend/pom.xml test` terminó con salida 0: 74 pruebas, 0 fallos, 0 errores y 1 omitida. Las exportaciones por GET exigen `Sec-Fetch` del mismo origen. El conector solo habilita TLS 1.2 y TLS 1.3 y negocia 1.3 si el cliente ofrece ambas. Los capítulos, el rango 3.3 y los avisos altos de Jetty en G5 siguen abiertos. No hay revisión independiente. Árbol base `43c74b8` con cambios locales. [Evaluación](../evidence/g4/ASVS-EXACTOS.md)

## 2026-12-11 15:23 UTC

**IMPLEMENTADO** el reemplazo del encuadre único de la guía rápida. Ahora describe Docker y sus tres contenedores, el front empaquetado y el de `ng serve`, el back del JAR y la creación de tablas con Flyway, la bitácora y la siembra de sobres. `node scripts/validate.mjs` y `node --test tests/rules.test.mjs` en `observatory/` terminaron bien. No se reejecutó el arranque.

## 2026-12-11 15:32 UTC

**IMPLEMENTADO** el corte de runtime a Oracle aislado. `scripts/start.ps1` fija el perfil `oracle` y lee los secretos de `.poc/docker-secrets`. Se retiró `application-h2.yaml` y el driver embebido quedó con alcance `test`, fuera del JAR. La guía, el README, ADR-009 y el observatorio describen ese arranque. La suite Maven no se reejecutó y sigue apuntando a su motor de prueba. Las evidencias históricas no se reescribieron.

## 2026-12-11 18:32 UTC

**VERIFICADO** T02 para la PoC. Se evaluaron ASVS 3.3.1, 3.3.2, 3.3.3 y 3.3.4 y se repitió 12.1.1. La corrida aislada terminó con cuatro pruebas aprobadas y salida 0. T05 quedó **VERIFICADO** con la evidencia de autorización existente y T06 ahora cita la verificación de UC-04. T10 y T11 siguen **EN PROGRESO** por la prueba de logs pendiente y el resultado fallido de G5, respectivamente. G1 queda **EN PROGRESO** para el runtime Oracle vigente y conserva el cierre histórico en H2. Se contrastó la guía de arranque con el perfil Oracle de los lanzadores. La revisión independiente sigue pendiente. [Cookies](../evidence/g4/ASVS-COOKIES.md) · [Matriz](security/ASVS-MATRIX.md) · [G1](../evidence/g1/BUILD-ARRANQUE.md)

## 2026-12-11 19:02 UTC

**G1 VERIFICADO** para dos instalaciones limpias y UC-01 por HTTPS contra el PDB Oracle 19c `UNIJUDG1`. Ambos builds y el JAR montado en Compose dieron el mismo SHA-256. La creación de una CDB nueva agotó 15 minutos. El PDB alternativo se creó desde el seed de la CDB de la PoC. El primer `audit-init` falló con `ORA-01031`; las dos concesiones de sinónimos privados corrigieron el aprovisionamiento. [Evidencia Oracle](../evidence/g1/ORACLE.md)

## 2026-12-11 19:08 UTC

**GAP-LOG-SECRETS VERIFICADO** para los escenarios probados. SEC-024 correlacionó dos denegaciones con sus advertencias y comprobó la ausencia de valores sensibles. También se verificaron los logs de los contenedores durante UC-01 y las salidas de los lanzadores. Windows guarda o reutiliza la semilla sintética en el archivo correspondiente. Docker muestra el comando para obtener el TOTP en una sesión privada. La guía y el Observatorio reflejan el cambio. La suite completa aprobó 73 de 74 casos y omitió el benchmark condicionado. Se detuvo la aplicación de prueba y se cerró el PDB `UNIJUDG1`. La revisión independiente sigue pendiente. [Evidencia de logs](../evidence/g4/GAP-LOG-SECRETS.md)

## 2026-12-11 19:22 UTC

**G5 FALLIDO** en la reejecución local. `assert-g5.ps1` salió con código `1` por dos avisos altos de Jetty `9.4.58.v20250814` en Maven Site `3.22.0`. OSV consultó 697 coordenadas y confirmó que el aviso histórico de Guava afecta a `33.6.0-jre`; la distribución actual de Maven usa `33.8.0-jre`. El aprovisionamiento usa DDL Oracle fijo y pasó con seis sinónimos privados en `UNIJUDG1`. Semgrep conservó las dos advertencias revisadas, Gitleaks registró cero hallazgos y Trivy cero avisos altos o críticos del sistema operativo. T11 sigue **EN PROGRESO**. La revisión independiente y la aprobación remota quedan pendientes. [Evidencia G5](../evidence/g5/G5-REEJECUCION-2026-12-11.md)

## 2026-12-11 19:40 UTC

**G5 APROBADO LOCALMENTE y T11 VERIFICADO PARA EL CORTE**, bajo ADR-012. Se reconstruyó el JAR, se repitieron los escaneos y se probó el aislamiento de Maven Site con trazas de Maven, SBOM y export de la imagen. Cuatro avisos de Jetty quedan visibles como auxiliares, 91 hallazgos de Ubuntu permanecen como residuales, cero bloqueantes y cero pendientes de clasificación. Las tres comprobaciones negativas del evaluador devolvieron salida 1. Quedan la ejecución remota para la publicación, la revisión independiente y el desglose ASVS de V13 y V15. [Evidencia y reproducción](../evidence/g5/G5-ALCANCE-2026-12-11.md) · [ADR-012](architecture/ADR-012-alcance-g5.md)

## 2026-12-14 18:00 UTC

**VERIFICADO** el corte de arranque por componente y plataforma. Los tres componentes respondieron en Docker y en consolas locales. Local usó un Oracle aislado ya aprovisionado. Se comprobó el proxy Angular en ambos modos y se consultó una causa sintética con sesión TOTP mediante Docker. Maven informó 88 pruebas, cero fallos y una omitida. El observatorio pasó su suite y sirvió el catálogo sin los índices externos. Se realizó revisión independiente. La evaluación de G5 para las nuevas imágenes y la aceptación humana permanecen pendientes. [Matriz RUN y huellas](../evidence/run/VALIDACION.md)

## 2026-12-14 18:40 UTC

**VERIFICADO** el aislamiento de npm al compilar el JAR con esbuild del frontend bloqueado. Maven completó 88 pruebas, cero fallos y una omitida. El JAR resultante sirvió Angular por HTTPS en modo Local con SkipBuild. Repeticiones adicionales del build quedaron bloqueadas por Windows Application Control al cargar el binding nativo de Rolldown. La revisión independiente confirmó que Maven conserva su ruta predeterminada para Docker. [Revalidación](../evidence/run/VALIDACION.md)

## 2026-12-14 18:50 UTC

**VERIFICADO** GET /api/v1/perfil en Oracle 19c. Antes del cambio, login TOTP 204 y perfil 503 en https://localhost:4200. SQL*Plus devolvió ORA-00936 para SELECT EXISTS en la lista de selección. PerfilRepository consulta ahora la presencia de una fila por clave primaria. Revisión independiente sin bloqueantes. Desde la raíz, .\start.ps1 -Mode Docker -Component Backend con Oracle publicado en 11521 reconstruyó solo la imagen del backend. Maven clean verify informó 88 pruebas, cero fallos y una omitida. En la imagen sha256:26b85da2e35c3360ecc28edd6ed107cd2774a3ef4e89678c28f70265565befc1, Invoke-WebRequest a https://localhost:4200/api/v1/perfil confirmó 401 sin sesión y 200 con no-store para consulta-demo (CONSULTA) y auditor-demo (AUDITOR). Base Git 43c74b8dfd9f0c81fc44c44616fecc92356517bc con cambios locales. Plataforma dejada disponible.

## 2026-12-14 19:16 UTC

Guía rápida y catálogo del Observatorio actualizados con el arranque separado de OpenBao, comprobación de sellado, ceremonia y conexión del vertical Oracle. Compose se validó con config --quiet. El catálogo y su prueba de reglas aprobaron y se regeneró el portal. El arranque de OpenBao no se reejecutó en este ajuste.

## 2026-12-14 19:23 UTC

El script TLS valida y reutiliza la identidad existente de OpenBao. Se ejecutó correctamente con los certificados locales. Se actualizaron guía y catálogo, se validó el Observatorio y se regeneró el portal. No se arrancó OpenBao.

## 2026-12-14 20:55 UTC

OpenBao 2.7.3 respondió inicializado y desellado, con Raft y healthcheck sano. La CA no confiable y el nombre incorrecto fueron rechazados. La consulta previa esperaba instancia sin inicializar y devolvió salida 1 al detectar el cambio de estado. La custodia, el respaldo y la restauración siguen sin evidencia de aceptación. [Estado](../evidence/crypto/openbao/status-2026-12-14.json)

## 2026-12-14 20:58 UTC

El operador informó la ceremonia OpenBao. La consulta independiente confirmó Shamir 3 de 5, instancia inicializada y desellada, y Raft activo. T04 queda en progreso hasta comprobar políticas, auditoría y roles. T05 sigue bloqueado hasta evidenciar respaldos, restauración de canario y activación firmada. [Estado](../evidence/crypto/openbao/ceremonia-status.json)

## 2026-12-14 21:00 UTC

El operador aportó una salida sanitizada de Transit, políticas y AppRole. La KEK v1 está configurada como no exportable. Queda pendiente comprobar auditoría y contenido de ACL, respaldos independientes, restauración y activación. [Evidencia](../evidence/crypto/openbao/ceremonia-configuracion.json)

## 2026-12-15 00:23 UTC · 14/12/2026 en Santiago

Hardening Transit **IMPLEMENTADO**. Maven `clean verify` aprobó 126 de 127 pruebas con una medición optativa omitida. OpenBao 2.7.3 aislado aceptó Java por TLS para metadatos, generación explícita, unwrap y rewrap. Oracle 19c aislado verificó restricciones de la vista, rechazo cerrado, espera de una segunda sesión y rollback. Observatorio validado y regenerado. El vertical UC-03 con escrituras y la recuperación coordinada siguen **BLOQUEADOS** por segunda copia independiente, respaldo Oracle/SCN, restauración y aprobación v2. La revisión independiente registró el límite de coordinación con el gestor externo. [Evidencia y huellas](../evidence/crypto/HARDENING-2026-12-14.md)

## 2026-12-15 00:53 UTC

Revisión del respaldo OpenBao. El servicio original responde inicializado y desellado. La prueba de snapshot simulado pasó con permisos de Windows tras una ejecución limitada por ACL del sandbox. Quedan pendientes las copias independientes y restauración de la instancia activa. [Resultado](../evidence/crypto/openbao/snapshot-revision-2026-12-15.json)

## 2026-12-15 · Conciliación operacional

Once artefactos principales y dieciséis piezas RMAN coinciden con sus SHA-256 declarados. CR-DR01 queda PARTIAL por recuperación de infraestructura y KEK v1. El corpus Transit, la independencia y la activación operativa siguen pendientes. El Observatorio pasó cinco pruebas, validación y build con NO APTO. Los originales de evidencia se conservaron. El aprovisionamiento reproducible de CRYPTOPDB está EN PROGRESO con autorización del usuario.

## 2026-12-15 13:17 UTC · Aprovisionamiento CRYPTOPDB

Apply, Apply repetido y Verify terminaron con salida 0. Flyway validó V1–V6 y la reaplicación ejecutó cero migraciones. Auditoría y cuatro suites de permisos reales verificadas. El gate permanece CLOSED, secuencia 0, CRYPTO_OWNER NONE y cero documentos Transit. La integración HTTP con Agent/OpenBao sigue pendiente. Evidencia en evidence/crypto/oracle/cryptopdb-provision-2026-12-15.json.

## 2026-12-15 15:40 UTC · Inventario de la línea base 1.0

**IMPLEMENTADO** el inventario documental, sin DDL y sin reejecutar la suite. El paquete conceptual quedó en `docs/security-baseline/` con las huellas de `SHA256SUMS.txt` comprobadas. El esquema Flyway V1–V6 queda legado. El destino es el modelo de ocho roles, 39 permisos y 43 tablas. La realineación de roles queda registrada: Consultor no crea, no hay rol Soporte y UC-04 se reescribe como acceso excepcional. Trazabilidad D01–D202: 188 implementaciones pendientes, 12 implementadas en componentes que se conservan, 4 verificaciones vigentes de alcance acotado, 7 verificaciones bloqueadas y 2 no aplicables (D71, D95). Commit de referencia `e2425a849f93319622da2125bc97b80c1c039bde`, con árbol de trabajo ya sucio. No se consultó Oracle ni OpenBao en vivo. [Inventario](security-baseline/inventario/INVENTORY.md) · [Brechas](security-baseline/inventario/GAP-ANALYSIS.md) · [Corte](security-baseline/inventario/ADECUACION-PLAN.md)

## 2026-12-15 15:45 UTC · `UNIJUD_APP` como base central

**DECIDIDO** y reflejado en el inventario. `UNIJUD_APP` es la base central. El modelo 1.0 nace vacío ahí. Si esa instancia no se puede borrar, se crea un PDB nuevo desde cero con un `UNIJUD_APP` vacío. `AUDIT_OWNER` sigue separado. No se ejecutó respaldo, DROP ni DDL. OpenBao no se modificó. La pregunta de claves lógicas sigue abierta. [Preguntas](security-baseline/inventario/QUESTIONS.md)

## 2026-12-15 16:00 UTC · DDL del modelo 1.0 redactado

**PENDIENTE** de ejecución. Quedó el DDL Oracle 19c en `docs/security-baseline/ddl/`, fuera de Flyway: 43 tablas en `UNIJUD_APP` (incluye las dos candidatas de cripto y recuperación) y 2 de bitácora en `AUDIT_OWNER`. La semilla carga 8 roles, 39 permisos y 75 asignaciones de la matriz. `DOCUMENTO_EXPORTAR` no se asigna a ningún rol. No hay `DROP` ejecutable, no se aplicó en Oracle y no se crearon claves en OpenBao. [DDL](security-baseline/ddl/README.md)

## 2026-12-15 16:06 UTC · DDL modelo 1.0 en UNIJUDPDB

**PARCIAL**. `sqlplus -s` dentro de `unijud-oracle`, servicio `UNIJUDPDB` (listener del host `127.0.0.1:11521`; el puerto `1521` del host no respondía). `CURRENT_SCHEMA=UNIJUD_APP` para `01` y `03`, `CURRENT_SCHEMA=AUDIT_OWNER` para `02`. `WHENEVER SQLERROR EXIT FAILURE ROLLBACK`. Sin DROP y sin OpenBao. Objetos creados a las 16:06:20 UTC.

- `01-unijud-app.sql` **fallido**. `ORA-01408` en `CREATE INDEX ix_persona_version_num` sobre `PERSONA_VERSION` (la unique `UK_PERSONA_VERSION_NUM` ya indexa esas columnas). Quedaron 22 tablas nuevas del modelo. No se crearon `CAUSA_PERSONA` ni lo posterior, incluida `SECURITY_REVISION`. `RESPALDO_RECUPERACION` ya existía desde 15:56:37 UTC y no se tocó. Presentes del modelo: 23 de 43.
- `02-audit-owner.sql` **aplicado**. `AUDITORIA_SEGURIDAD` y `AUDITORIA_DECISION_REGLA`, triggers `TRG_AUD_APPEND_ONLY` y `TRG_ADR_APPEND_ONLY` en VALID. `INSERT` a `AUDIT_WRITER` y `SELECT` a `AUDIT_READER`. Siguen `EVENTO_AUDITORIA`, `DELEGACION_CAUSA` y `REVOCACION_DELEGACION`.
- `03-seed-catalogo.sql` **fallido**. `ORA-00942` en `INSERT INTO security_revision`. El `ROLLBACK` dejó la semilla en 0. Roles 0, permisos 0, `ROL_PERMISO` 0, filas de `DOCUMENTO_EXPORTAR` 0, `SECURITY_REVISION` ausente.

Siguen `USUARIO`, `ROL`, `PERMISO`, `ROL_PERMISO`, `CAUSA_PUBLICA` y `PERFIL_JUDICIAL`. No es cierre de gate.
## 2026-12-17 · Centralización PEP y matriz de endpoints

**EN PROGRESO.** Se añadió `AuthorizationPep` con contrato sujeto/acción/recurso/contexto y decisión correlacionable; `ReservedCaseAuthorization` lo adapta para causas reservadas. Se publicó la matriz de autorización y se actualizó el Observatorio. La migración de `ModeloServicio` y las pruebas negativas parametrizadas siguen pendientes. La compilación y Oracle E2E no se ejecutaron porque el entorno actual no dispone de JDK/JAVA_HOME válido; además, los puertos locales 1521/11521 no fueron alcanzables y Docker quedó bloqueado por permisos. [Intento Oracle](../evidence/authorization/ORACLE-E2E-ATTEMPT-2026-12-17.md). Los privilegios DBA, retención institucional y custodia externa quedan fuera del alcance del área de desarrollo y requieren aceptación del equipo responsable.
**Actualización:** las comprobaciones de permisos base de `ModeloServicio` ahora pasan por helpers PEP internos (`tienePermiso`/`tienePermisos`); se conservan separadas las reglas de objeto, tribunal, clasificación y DENY. La compilación y las pruebas Java siguen pendientes de un JDK disponible.

## 2026-12-17 · Revisión de vigencia de G5

**G5 NO EVALUADO para el corte actual.** El plan y el Observatorio conservaban la etiqueta **VERIFICADO EN POC**, pero la evidencia enlazada corresponde a ejecuciones del 11/12/2026. No demuestra el estado posterior del árbol, Java 25.0.5.1+2, las imágenes actuales ni los cambios de API/autorización. Se corrigió la etiqueta para evitar trasladar evidencia histórica a un artefacto distinto. Los criterios vigentes requieren repetir build reproducible, SBOM CycloneDX, SCA/OSV, SAST, Gitleaks, Trivy, resolución de plugins y distribución Maven, con manifiesto, hash de artefacto, clasificación completa y revisión independiente. Hasta esa ejecución, G5 permanece **PENDIENTE** y no debe presentarse como aprobado.

## 2026-12-17 — Backend 01: PEP común para el modelo general

- Estado: **IMPLEMENTADO; VERIFICACIÓN E2E BLOQUEADA**.
- Se agregó `ModeloAuthorizationPep`, conectado a `ModeloServicio`, para que
  las operaciones del modelo vuelvan a evaluar el permiso base por solicitud
  mediante el contrato común `AuthorizationPep`.
- Se conservaron en el servicio las decisiones de objeto: tribunal,
  clasificación, reglas `ALLOW`/`DENY`, propiedad, vigencia y auditoría durable.
- La política usa el `Clock` de la aplicación; no introduce una fuente de
  tiempo independiente y no cachea decisiones.
- Compilación ejecutada con Java 25.0.5.1 y Maven 3.9.16: **BUILD SUCCESS**.
- `ModeloCasosTest`: no verificable en este corte porque Oracle no tiene
  listener en `127.0.0.1:1521` (`ORA-12541`). También quedan pruebas aisladas
  con configuración H2/driver incompatible, registradas en sus reportes.
- Pendiente: levantar Oracle aislado autorizado, ejecutar pruebas positivas y
  negativas del modelo, comprobar auditoría de decisiones y producir evidencia
  ligada al commit/árbol evaluado.

## 2026-12-17 — Alcance institucional y preparación E2E

- ADR-017 aprobado: la PoC demuestra controles técnicos de cadena de
  suministro en laboratorio; aceptación institucional, DBA, continuidad,
  custodias y políticas productivas quedan fuera de alcance y se conservan
  como ruta posterior.
- Preparación E2E: secretos sintéticos requeridos existen en `.poc/`, pero el
  listener Oracle `127.0.0.1:1521` no está disponible y
  `ORACLE_19C_IMAGE` no está configurada. No se inició Docker ni se tocaron
  volúmenes.
- Próximo paso operativo: configurar la imagen Oracle autorizada en la sesión,
  levantar el Compose aislado y ejecutar `scripts/uc02-docker-e2e.ps1`; luego
  ampliar a los escenarios positivos/negativos del modelo y generar el bundle
  de evidencia del corte.

| 2026-12-17 19:31 | **VERIFICADO** | Reejecución de `scripts/negative-matrix.ps1` contra `unijud-app`: 81 filas, 0 fallos, certificado SHA-256 `877482DDC7853E779A2784D6F492C2C0F4CAB7449B0E2362A3A08BFD5679B397`. Se conserva el resultado en `evidence/authorization/negative-matrix/resultado.json`. | La primera tentativa tuvo un 401 de login antes de recorrer la matriz; la repetición completa pasó. Grant y algunos escenarios de estado siguen limitados por el comportamiento 503 ya documentado. Falta revisión independiente. |
| 2026-12-17 19:30 | **VERIFICADO** | E2E UC-02 reejecutado contra Docker/Oracle: login civil/laboral/admin `204`, acceso autorizado `200`, tribunal incorrecto `403` vacío, revocación `204` y sesión revocada `401`. Certificado SHA-256 `877482DDC7853E779A2784D6F492C2C0F4CAB7449B0E2362A3A08BFD5679B397`. | Falta revisión independiente, repetir el flujo de grant cuando la bitácora confirme el alta y aceptación humana. |
| 2026-12-17 19:37 | **PARCIAL** | B08 ejecutado contra Oracle aislado: BUILD SUCCESS, 1 prueba sin fallos; flujo público sin errores en concurrencia 1/10/25/50 y datos de CPU/heap/latencia generados. SBOM de cadena de suministro generado para 557 coordenadas únicas. | La ruta reservada no se midió: alta del grant respondió `503`. El cierre de rendimiento/resiliencia y de criptografía E2E requiere resolver ese bloqueo. [Evidencia B08](../evidence/g7/B08-EXECUTION-2026-12-17.md) |
| 2026-12-17 16:47 | **EN PROGRESO** | El `503` de grants no se explica por catálogo ausente: Oracle contiene las 11 claves requeridas, 3 ámbitos abiertos, 6 raíces de causa y 10 usuarios activos. El controlador ocultaba la causa de persistencia al traducir cualquier error a `503`; se agregó logging seguro de tipo de excepción y causa técnica, sin secretos ni contenido. Compilación Java 25: BUILD SUCCESS. | Falta reconstruir/reiniciar `unijud-app` con este cambio, repetir el grant autorizado y leer el diagnóstico. El contenedor actual aún ejecuta la imagen anterior. |
| 2026-12-17 19:59 | **PARCIAL** | Reejecución contra `unijud-poc:local` reconstruida: UC-02 pasó (`204/200/403/204/401`) y matriz negativa pasó `81/81`, 0 fallos. Certificado SHA-256 `A124397AB3F52AAFB668DE2C88A72421D7389F2B63BC2AC069454CC7560474CC`. | El grant autorizado continúa en `503`; la imagen no emitió el diagnóstico agregado al controlador. Hay que confirmar que el JAR desplegado contiene ese cambio y aislar la excepción en `DelegationService/AuditStorage` o en la transacción Oracle. |
| 2026-12-17 20:25 | **PARCIAL** | Se eliminó la suite H2 autorizada y se dejó la suite ejecutable contra Oracle aislado. `mvn clean verify` terminó con 87 pruebas, 0 fallos, 0 errores y 1 omitida (benchmark B08 opcional). La imagen `unijud-poc:local` fue reconstruida y `unijud-app` quedó saludable. | La matriz posterior no pudo cerrar el grant: una primera ejecución encontró el certificado TLS antes de su generación y la siguiente recibió `401` para `lector-civil`; por tanto no hay nueva evidencia funcional. El controlador ahora registra la primera causa técnica no sensible para aislar el `503`. El build Docker empaqueta sin pruebas porque el builder no tiene acceso al Oracle del host; la verificación Oracle queda respaldada por Maven en el host. |
# Corte 2026-12-21 — en progreso / bloqueado

Se ejecutó el nuevo corte contra el árbol actual. Resultado backend: 77 pruebas, 61 aprobadas, 0 fallidas, 15 errores y 1 omitida; los errores son `ORA-12541` por ausencia del listener Oracle local requerido por `ModeloCasosTest`. Frontend build, frontend security-check, tests del Observatorio y validación del modelo esperado pasaron. El modelo desplegado permanece `NO_VERIFICADO`.

Evidencia: `evidence/current-cut/RUN-2026-12-21.md` y `backend/target/surefire-reports/`. Próxima acción: habilitar únicamente la infraestructura Oracle aislada autorizada y repetir; después corregir los errores del contrato API. No se declara ningún control funcional Oracle como VERIFICADO por esta corrida.

