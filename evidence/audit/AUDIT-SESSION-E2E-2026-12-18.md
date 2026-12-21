# Evidencia E2E de auditoría de sesión

- Fecha UTC: 2026-12-18
- Entorno: Docker Desktop, Oracle aislado publicado en `host.docker.internal:1521`, esquema `UNIJUD_APP`.
- Comando: `docker build --progress=plain -f docker/image/Dockerfile --secret ... --build-arg POC_TEST_ORACLE_HOST=host.docker.internal --build-arg RUN_ORACLE_TESTS=1 -t unijud-poc:oracle-audit-login .`
- Resultado: `BUILD SUCCESS`.
- Suite: `Tests run: 73, Failures: 0, Errors: 0, Skipped: 1`.
- Prueba específica: `ModeloCasosTest.auditoriaPersistidaIncluyeLoginFallidoExitosoYLogout`.
- Verificación: la prueba ejecuta login fallido (`401`), login exitoso (`204`), logout (`204`) y consulta directamente Oracle para comprobar `SESSION_LOGIN_FAILED/DENY`, `SESSION_LOGIN_SUCCEEDED/PERMIT` y `SESSION_LOGOUT/PERMIT`.
- Alcance: evidencia ejecutable del corte actual; no implica cierre de otras brechas de identidad o rutas históricas.
