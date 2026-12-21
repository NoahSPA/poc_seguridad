# Matriz endpoint → prueba → resultado

## Corte

- Fecha: 2026-12-18
- Entorno: Docker, Oracle `UNIJUDPDB`, esquema `UNIJUD_APP`
- Comando de ejecución: `docker build --network host --build-arg RUN_ORACLE_TESTS=1 --build-arg POC_TEST_ORACLE_HOST=host.docker.internal -f docker/image/Dockerfile -t unijud-poc:oracle-test-current .`
- Resultado de la suite: `BUILD SUCCESS`.
- Imagen: `unijud-poc:oracle-test-current`

## Rutas que estaban sin asociación individual

| Endpoint | Prueba positiva | Prueba negativa | Resultado |
|---|---|---|---|
| `GET /api/v1/perfil` | `ModeloCasosTest.puenteYConsultaDelModelo` | `ModeloCasosTest.rolCerradoNiegaLaSiguienteLlamadaYElLogoutInvalida` | VERIFICADO |
| `GET /api/v1/modelo/permisos` | `ModeloCasosTest.puenteYConsultaDelModelo` | `ModeloCasosTest.puenteYConsultaDelModelo` | VERIFICADO |
| `GET /api/v1/modelo/causas` | `ModeloCasosTest.puenteYConsultaDelModelo` | `ModeloCasosTest.accesoPorTribunalYModificacion` | VERIFICADO |
| `POST /api/v1/modelo/causas` | `ModeloCasosTest.altaPermiteElegirPublicaOReservadaYElServidorConservaLaClasificacion` | `ModeloCasosTest.puenteYConsultaDelModelo` | VERIFICADO |
| `POST /api/v1/modelo/causas/modificacion` | `ModeloCasosTest.accesoPorTribunalYModificacion` | `ModeloCasosTest.rolCerradoNiegaLaSiguienteLlamadaYElLogoutInvalida` | VERIFICADO |
| `GET /api/v1/modelo/documentos` | `ModeloCasosTest.documentoCifradoYSuModificacion` | `ModeloCasosTest.documentoCifradoYSuModificacion` | VERIFICADO |
| `GET /api/v1/modelo/documentos/{id}/contenido` | `ModeloCasosTest.documentoCifradoYSuModificacion` | `ModeloCasosTest.documentoCifradoYSuModificacion` | VERIFICADO |
| `POST /api/v1/modelo/reservas` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | VERIFICADO |
| `POST /api/v1/modelo/reservas/levantamiento` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | VERIFICADO |
| `POST /api/v1/modelo/autorizaciones` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | `ModeloCasosTest.falloForzadoDeAuditoriaRevierteGrant` | VERIFICADO |
| `POST /api/v1/modelo/autorizaciones/revocacion` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | VERIFICADO |
| `GET /api/v1/modelo/simulacion` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | VERIFICADO |
| `GET /api/v1/modelo/reglas` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | `ModeloCasosTest.reservaAutorizacionYSimulacion` | VERIFICADO |
| `POST /api/v1/modelo/roles` | `ModeloCasosTest.asignarRolPermisoYModificarAsignacionYBorrador` | `ModeloCasosTest.asignarRolPermisoYModificarAsignacionYBorrador` | VERIFICADO |
| `POST /api/v1/modelo/roles/cierre` | `ModeloCasosTest.asignarRolPermisoYModificarAsignacionYBorrador` | `ModeloCasosTest.asignarRolPermisoYModificarAsignacionYBorrador` | VERIFICADO |
| `POST /api/v1/modelo/usuarios` | `ModeloCasosTest.altaYBajaDeUsuario` | `ModeloCasosTest.altaYBajaDeUsuario` | VERIFICADO |
| `POST /api/v1/modelo/usuarios/baja` | `ModeloCasosTest.altaYBajaDeUsuario` | `ModeloCasosTest.altaYBajaDeUsuario` | VERIFICADO |
| `GET /api/v1/modelo/catalogo/permisos` | `ModeloCasosTest.crearRolConPermisosMarcados` | `ModeloCasosTest.crearRolConPermisosMarcados` | VERIFICADO |
| `POST /api/v1/modelo/roles/definicion` | `ModeloCasosTest.crearRolConPermisosMarcados` | `ModeloCasosTest.crearRolConPermisosMarcados` | VERIFICADO |
| `POST /api/v1/modelo/permisos` | `ModeloCasosTest.asignarRolPermisoYModificarAsignacionYBorrador` | `ModeloCasosTest.asignarRolPermisoYModificarAsignacionYBorrador` | VERIFICADO |

## Límites que permanecen abiertos

- La matriz demuestra ejecución de backend Oracle; no sustituye el recorrido visual del navegador.
- Las rutas estáticas (`/`, `/index.html`, `/main.js`, `/styles.css`) requieren una prueba HTTP separada.
- La asociación formal en `observatory/data/endpoints.json` debe sincronizarse con esta matriz en el siguiente paso; no se modificaron KPI sin esa sincronización.
- La revisión independiente y la aceptación humana siguen pendientes.

## Recursos estáticos

Ejecutado con `pwsh -NoProfile -ExecutionPolicy Bypass -File scripts/e2e-static-endpoints.ps1` contra `https://localhost:4200`:

| Recurso | Estado | Tipo | Bytes |
|---|---:|---|---:|
| `/` | 200 | `text/html` | 424 |
| `/index.html` | 200 | `text/html` | 424 |
| `/main.js` | 200 | `text/javascript` | 100725 |
| `/styles.css` | 200 | `text/css` | 8796 |

La asociación de `API-UI` quedó sincronizada con el smoke test estático.
