# Evidencia de runtime Docker y lectura Oracle — 17 de diciembre de 2026

**Estado:** PARCIAL, no equivale a 7/7.

## Runtime

`docker compose -f docker/compose/compose.yaml ps` mostró los servicios
`unijud-oracle`, `unijud-app`, `unijud-poc-observatory-1` y
`unijud-poc-frontend-1` en estado `running`; Oracle y backend reportaron
`healthy`. Los logs del backend contienen `Started UnijudApplication` y el
perfil activo `oracle`.

## Consulta directa de solo lectura

Desde `unijud-oracle`, usando `sqlplus` y las credenciales sintéticas montadas
en `unijud-app`, la conexión a `//localhost:1521/UNIJUDPDB` respondió:

| Consulta | Resultado |
|---|---:|
| servicio / esquema `UNIJUD_APP` | `UNIJUDPDB / UNIJUD_APP` |
| `COUNT(*) FROM UNIJUD_APP.USUARIO` | `11` |
| `COUNT(*) FROM UNIJUD_APP.CAUSA_RESTRINGIDA` | `4` |
| `COUNT(*) FROM UNIJUD_APP.PERFIL_JUDICIAL` | `3` |
| `AUDIT_OWNER.AUDITORIA_SEGURIDAD` vía `AUDIT_READER` | `0` |
| `AUDIT_OWNER.AUDITORIA_DECISION_REGLA` vía `AUDIT_READER` | `0` |

La lectura no ejecutó DDL ni DML. La cuenta DBA, sus grants y la retención
institucional permanecen fuera del alcance del área de desarrollo.

## Pruebas negativas ejecutadas

Desde `unijud-app`, `curl -k` sin sesión contra cuatro rutas sensibles produjo
`401` y cuerpo de tamaño `0` en cada caso: permisos del modelo, causa pública,
causa reservada y pesquisa de auditoría.

## E2E autenticado UC-02

El 2026-12-17T14:20:49Z, `powershell -NoProfile -File .\scripts\uc02-docker-e2e.ps1`
leyó una sola vez `/tmp/unijud-tls/localhost.pem` de `unijud-app` y lo usó en
todas las llamadas. SHA-256 del PEM: `9CA4B32DA5CC65AAFB9B74DDCDE694B779215E76447B328451CC32D0258E69A3`.
`docker cp` no entrega ese archivo; la lectura con `docker exec cat` no regenera la clave.
El contenedor se reinició antes de esta corrida para cargar el JAR, y ese arranque
emitió el certificado que el arnés conservó hasta el final.

| Paso | Resultado |
|---|---|
| Login `lector-civil`, `lector-laboral` y `admin-demo` | `204` |
| `GET /api/v1/causas/reservadas?rit=C-310-2026` como `lector-civil` | `200` `{"resultado":"AUTORIZADO"}` |
| La misma causa como `lector-laboral` | `403` y cuerpo de tamaño 0 |
| `POST /api/v1/sesion/revocacion` de `lector-civil` por `admin-demo` | `204` |
| La misma sesión civil después de la revocación | `401` |

La consulta `SELECT EXISTS` de `AdminPermisosRepository` devolvía `503` en Oracle.
Quedó como `COUNT(*)`. `mvn -B -ntp -DskipTests -f backend/pom.xml package` terminó
con salida 0. JAR `4D34BFDD4AD0D23396EDB295CFCEFB4CEB380F06D8DCBBC65F2FB685444DE8DA`.
La suite Maven completa no se reejecutó. No hay revisión independiente. La retención
y la aceptación humana siguen pendientes.
