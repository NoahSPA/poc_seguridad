# Cierre de auditoría — corte 2026-12-18

## Verificado

- Oracle aislado como persistencia de `auditoria_seguridad`.
- Evento persistido consultado directamente desde Oracle para `MODEL_CAUSA_CONSULTADA`.
- Resultado, IP y User-Agent comprobados en la fila.
- Grants y revocaciones escriben su evento dentro de la transacción del servicio.
- Denegación autenticada del filtro Spring Security instrumentada.
- Denegación anónima instrumentada por el entry point usando request ID.
- Migración V10 idempotente para `IP_ORIGEN`, `AGENTE` y `DISPOSITIVO_REF`.

## Ejecución

Comando: build Docker con `RUN_ORACLE_TESTS=1` y `POC_TEST_ORACLE_HOST=host.docker.internal`.

Resultado: 69 tests, 0 fallos, 0 errores, 1 omitido, `BUILD SUCCESS`.

## Pendiente

- Ejecutar el escenario E2E que fuerza `poc.audit.force-failure=true` y comprobar rollback de grant y revocación.
- Ejecutar E2E anónimo contra una ruta protegida y consultar la fila resultante.
- Repetir todos los flujos de usuario, roles, permisos, grants, revocación y causas reservadas con aserciones de eventos.
- Arrancar el runtime desde un esquema limpio y verificar que Flyway registre V10 formalmente.
- Publicar esta evidencia y los estados resultantes en el Observatorio.

La matriz detallada está en `evidence/audit/AUDIT-E2E-MATRIX-2026-12-18.md`. Los eventos sin flujo vigente se conservan como `PENDIENTE` o `NO APLICABLE`; no se presentan como controles logrados.
