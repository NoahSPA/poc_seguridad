# PoC UNIJUD

PoC de seguridad judicial con Angular, Spring Boot, Oracle aislado y un observatorio de evidencias. Consulta la [Guía Rápida](docs/operations/GUIA-RAPIDA.md) para preparar el entorno y operar los servicios.

Desde la raíz en PowerShell 7.4+:

```powershell
.\start.ps1
.\start.ps1 -Mode Docker   # Requiere ORACLE_19C_IMAGE autorizada
.\start.ps1 -Mode Local    # Requiere Oracle aislado ya aprovisionado
```

| Componente | Arranque independiente desde la raíz | Documentación |
|---|---|---|
| Backend | `.\backend\start.ps1 -Mode Local` | [Backend](backend/README.md) |
| Frontend | `.\frontend\start.ps1 -Mode Local` | [Frontend](frontend/README.md) |
| Observatorio | `.\observatory\start.ps1 -Mode Local` | [Observatorio](observatory/README.md) |

Los tres aceptan `-Mode Docker`. Usa `status.ps1`, `stop.ps1` y `restart.ps1` con el mismo modo y, opcionalmente, `-Component`. Desde la raíz, `.\scripts\start.ps1 -BuildOnly` conserva el build y la verificación del JAR. El [informe RUN](evidence/run/VALIDACION.md) registra las comprobaciones de operabilidad.

## Consulta inicial

Flyway, al arrancar contra Oracle, carga dos causas públicas sintéticas. Esas filas permanecen en el volumen. Los metadatos iniciales son RIT, tipo de procedimiento, tribunal sintético y estado.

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
