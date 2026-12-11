# Arranque y persistencia con Docker Compose

**VERIFICADO** el 10 de diciembre de 2026 a las 17:16 UTC en Docker Desktop para Windows, contexto `desktop-linux`, Docker Engine `29.7.2` Linux amd64 y Compose `v5.5.0`. El build usó Node `24.24.0`, Maven `3.9.12` y Temurin `21.0.10`. El contenedor ejecutó Temurin `21.0.13.1+2`.

| Artefacto | SHA-256 |
| --- | --- |
| `/app/app.jar` | `09871b4197ab0e6f8f8bc85717e6c87d7e2d854ee07afddcf5d0663174b591c8` |
| `unijud-poc:local` | `148e85caaaac5e57ef7bb69ef76cfa2960ce1f748acb3a2019f39a825da6f6a3` |
| `docker/compose.yaml` | `4f2da364253a645f26a2507cd16fb188204115905f3f7618e633d9cb3abd66de` |

## Build y arranque

```powershell
docker compose -f docker/compose/compose.yaml config --quiet
.\docker\scripts\start.ps1
$compose = @('-f', 'docker/compose/compose.yaml')
docker compose @compose ps --all
docker compose @compose exec -T app sha256sum /app/app.jar
```

Angular compiló desde el lockfile. Maven ejecutó `clean verify` con 38 pruebas, cero fallos, cero errores y cero omisiones. Flyway aplicó cinco migraciones y emitió la advertencia de que H2 `2.4.240` supera su versión verificada `2.3.232`. Compose mostró `audit-init` con salida `0` y `app` en estado `healthy`. La inspección del contenedor confirmó UID `10001`, sistema de archivos raíz de solo lectura, capacidades descartadas, puerto publicado en `127.0.0.1:8443` y ausencia del secreto propietario de auditoría en `app`.

## Pruebas HTTP con certificado verificado

El cliente de prueba HTTPS confió en el PEM exportado de `app` y mantuvo una sesión por cuenta. Se comprobaron los atributos `Secure`, `HttpOnly` y `SameSite=Strict` de la cookie. Para reproducir los pasos, usa las cuentas de prueba, el PEM y las rutas documentadas. [Operación Docker](../../docker/README.md) · [Contratos HTTP y CSRF](../../docs/api/INVENTARIO.md)

| Comprobación | Resultado observado |
| --- | --- |
| UI en `/` y `/main.js` | `200`, HTML de UNIJUD y bundle servido por HTTPS. |
| Consulta pública `C-100-2026` | `401` anónimo, `200` autenticado y `401` tras cerrar sesión. |
| Contenido reservado `C-310-2026` | `403` con consulta o lectura laboral, `200` con lectura civil. |
| Pesquisa | `403` con consulta, `200` con auditor. El resultado incluyó el evento correlacionado con el `X-Request-ID` de la entrega. |
| Simulación excepcional | Soporte obtuvo `200` para el ejemplo y `403` para el adjunto. Administración concedió el permiso con motivo y ticket (`201`), soporte obtuvo el adjunto (`200`) y la revocación produjo nuevamente `403`. |
| Delegación y persistencia | Lectura civil concedió un permiso temporal a consulta (`201`). Consulta obtuvo el adjunto (`200`) al repetir `up --wait` y después de `restart app`, con una sesión nueva. Pesquisa recuperó el evento original por el mismo ID. Tras revocar (`204`), consulta volvió a recibir `403`. |

Para el ciclo de persistencia, ejecuta `docker compose @compose up --wait`, `docker compose @compose restart app` y `docker compose @compose up --wait`. Exporta el PEM nuevo antes de volver a consultar. La verificación cubre el reinicio de la aplicación con el volumen existente. [Revisión posterior y corrección de Flyway](REVISION.md)
