# PoC UNIJUD

Arranque local de la consulta de causas públicas por RIT. Angular 22.3 y Spring Boot 4.0.10 se empaquetan en un solo JAR y se sirven desde el mismo origen HTTPS.

## Arranque con Docker Desktop

Desde la raíz, ejecuta `.\docker\scripts\start.ps1` en PowerShell. Compose habilita los fixtures públicos, reservados y de auditoría con HTTPS local. [Guía de Docker](docker/README.md)

## Arranque en Windows x64

Desde la raíz, en PowerShell 7.4 o superior, ejecuta:

```powershell
.\scripts\start.ps1
```

El primer arranque descarga Node.js `24.24.0`, Temurin `21.0.13.1+2` y Maven `3.10.3` en `.tools/`, verifica las sumas de los archivos e instala dependencias desde npm y Maven Central. Luego compila Angular con `npm ci`, ejecuta las pruebas de Spring Boot y empaqueta el resultado. El directorio `.tools/` conserva las herramientas y cachés para las siguientes ejecuciones.

El script pide una clave sintética de 15 a 128 caracteres con entrada oculta. Cuando Spring Boot indique que inició, abre [la consulta local](https://127.0.0.1:8443/), ingresa como `consulta-demo` con esa clave y busca `C-100-2026` u `O-200-2026`. El servidor escucha en `127.0.0.1`. El script genera un certificado autofirmado por ejecución y muestra la ruta del PEM. Si el navegador solicita una excepción, comprueba que el certificado coincide con ese PEM y limita la excepción a la dirección local. Usa **Cerrar sesión** para invalidar la sesión y `Ctrl+C` en PowerShell para detener el servidor.

Para compilar y probar sin dejar un servidor en ejecución, usa `.\scripts\start.ps1 -BuildOnly`.

## Consulta inicial

La migración de Flyway carga dos causas públicas sintéticas en H2 en memoria. Reiniciar la aplicación vuelve a cargar las mismas causas. Los metadatos iniciales son RIT, tipo de procedimiento, tribunal sintético y estado.

| Solicitud | Resultado |
| --- | --- |
| `GET /api/v1/causas/publicas?rit=C-100-2026` con sesión válida | `200` y los metadatos públicos. |
| `GET /api/v1/causas/publicas?rit=C-100-2026` sin sesión válida | `401`, sin cuerpo. |
| `GET /api/v1/causas/publicas?rit=C-999-2026` con sesión válida | `404`, sin cuerpo. |
| `GET /api/v1/causas/publicas?rit=INVALIDO` con sesión válida | `400`, sin cuerpo. |

Para comprobar el `401` anónimo de la API, usa el PEM que imprimió el script:

```powershell
curl.exe --cacert '<ruta al PEM>' -i 'https://127.0.0.1:8443/api/v1/causas/publicas?rit=C-100-2026'
```

Las cuentas sintéticas y sus sesiones pertenecen solo a la ejecución local. Spring Security renueva el identificador al autenticar e invalida la sesión al salir. La inactividad tiene un límite de 15 minutos y la duración absoluta es de ocho horas. El catálogo definitivo de metadatos queda pendiente de acuerdo. [Inventario de API](docs/api/INVENTARIO.md) · [Plan de implementación](docs/IMPLEMENTATION-PLAN.md).

## Consulta reservada de prueba

Inicia la PoC con `.\scripts\start.ps1 -ReservedFixtures` y define una clave sintética distinta para cada cuenta cuando se solicite. En la pantalla de consulta, ingresa el RIT y pulsa **Verificar acceso reservado**.

| Cuenta de prueba | `C-310-2026` · Civil | `O-410-2026` · Laboral |
| --- | --- | --- |
| `consulta-demo` | `403` | `403` |
| `lector-civil` | `200` | `403` |
| `lector-laboral` | `403` | `200` |

El `200` confirma la autorización. La entrega de contenido reservado depende de la integración con auditoría durable. [Decisión de autorización](docs/architecture/ADR-003-autorizacion-causa-reservada.md)

## Verificación de cifrado reservado

Ejecuta `.\scripts\start.ps1 -ReservedFixtures -EncryptedFixtures`. Después de iniciar sesión como `lector-civil`, la ruta `GET /api/v1/causas/reservadas/contenido/verificacion?rit=C-310-2026` debe responder `204` en el mismo origen HTTPS. La respuesta confirma el descifrado autenticado en el servidor. [Operación y rotación de KEK](docs/operations/ROTACION-KEK.md)

## Entrega reservada y pesquisa

Configura la bitácora local y arranca con `-ReservedFixtures -EncryptedFixtures -AuditFixtures`. La API de entrega confirma un evento durable antes de enviar el adjunto. La API de pesquisa exige el perfil auditor y registra la propia consulta antes de devolver la página. [Guía de auditoría local](docs/operations/AUDITORIA-LOCAL.md)
