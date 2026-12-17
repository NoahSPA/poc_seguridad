# Intento de Oracle E2E — 17 de diciembre de 2026

**Estado:** NO EJECUTADO  
**Motivo:** el proceso de la PoC no pudo abrir conexión TCP al Oracle aislado desde este entorno.

## Comprobaciones realizadas

| Comprobación | Resultado |
|---|---|
| `Test-NetConnection 127.0.0.1 -Port 1521` | `TcpTestSucceeded=false` |
| `Test-NetConnection 127.0.0.1 -Port 11521` | `TcpTestSucceeded=false` |
| `docker ps` | `permission denied` al acceder a Docker Desktop Linux engine |

No se ejecutó Maven, no se autenticó contra Oracle y no se modificaron datos,
esquemas, credenciales ni pruebas. La disponibilidad declarada por el usuario
queda pendiente de demostrarse desde el mismo entorno de ejecución del backend.
Los privilegios DBA no forman parte de este intento ni del alcance del área de
desarrollo.
