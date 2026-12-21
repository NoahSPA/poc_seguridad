# Evidencia API modelo — ejecución Oracle

## Identificación

- Fecha de fin UTC: 2026-12-18T15:18:46Z
- Entorno: Docker BuildKit, Oracle aislado `UNIJUDPDB`, Java 25.0.5.1, Spring Boot 4.0.10
- Comando: `docker build --network host --build-arg RUN_ORACLE_TESTS=1 --build-arg POC_TEST_ORACLE_HOST=host.docker.internal -f docker/image/Dockerfile -t unijud-poc:oracle-test-current .`
- Resultado global: 71 pruebas, 70 aprobadas, 0 fallos, 0 errores, 1 omitida
- Resultado `ModeloCasosTest`: 13 aprobadas, 0 fallos, 0 errores, 0 omitidas
- Artefacto: imagen `unijud-poc:oracle-test-current`

## Métodos ejecutados

`puenteYConsultaDelModelo`, `accesoPorTribunalYModificacion`, `rolCerradoNiegaLaSiguienteLlamadaYElLogoutInvalida`, `documentoCifradoYSuModificacion`, `reservaAutorizacionYSimulacion`, `asignarRolPermisoYModificarAsignacionYBorrador`, `crearRolConPermisosMarcados`, `altaYBajaDeUsuario`, `mutacionSinCsrfQuedaDenegada`, `pesquisaSoloDelAuditor`, `auditoriaPersistidaIncluyeOperacionYContexto`, `denegacionAnonimaQuedaEnLaBitacora` y `falloForzadoDeAuditoriaRevierteGrant`.

## Alcance comprobado

La ejecución cubre consultas y altas del modelo, autorización por tribunal y permiso, modificación de causas, documentos cifrados, reserva y levantamiento, grants y revocación, simulación, roles, usuarios, CSRF, pesquisa, auditoría persistida, denegación anónima y rollback por falla de auditoría.

## Límites

Esta evidencia no demuestra por sí sola recorrido visual de navegador, cobertura de cada ruta exacta del inventario API, prueba de Transit en el flujo de documento, asignación de `DOCUMENTO_EXPORTAR`, ni revisión humana independiente.
