# Revisión independiente y nuevo arranque Docker

Verificado el 10/12/2026 a las 19:01 UTC en Docker Desktop para Windows, contexto `desktop-linux`, Engine `29.7.2` Linux amd64 y Compose `v5.5.0`. El revisor independiente de la implementación hizo dos pasadas de solo lectura sobre el corte Docker y los cambios derivados.

| Hallazgo | Corrección y resultado |
| --- | --- |
| Medio. El arranque podía usar un contexto Docker remoto seleccionado en la consola. | El script y la guía seleccionan `desktop-linux`. El puerto publicado observado fue `127.0.0.1:8443`. |
| Medio. Una página pública sana ocultaba problemas de credenciales o permisos de la bitácora. | La aplicación comprueba lector, escritor y permisos al iniciar. La prueba Maven cubre credenciales de ambos roles y la pérdida de `INSERT`. Un contenedor aislado con clave de escritura incorrecta terminó con error antes de crear el marcador de disponibilidad. |
| Medio. Si se perdía el archivo H2 y quedaba su marcador, el inicializador podía empezar con una bitácora nueva. | Un contenedor aislado con marcador y sin `.mv.db` terminó con error y se confirmó que el archivo siguió ausente. |
| Medio. La configuración de Docker carecía de una vía para aprovisionar claves públicas de posesión. | Compose admite las claves públicas opcionales por cuenta y omite las variables ausentes. En HTTPS, la solicitud de desafío sin clave recibió `403`. Una firma Ed25519 válida permitió la entrega (`200`) y su reutilización fue denegada (`403`). |
| Bajo. El frontend de BuildKit usaba una etiqueta mutable y la caché local de Maven admitía escrituras simultáneas. | El frontend quedó fijado por digest y la caché usa `sharing=locked`. El build terminó correctamente. |

## Flyway y H2

Spring Boot 4.0.10 administra Flyway 11.14.1 y H2 2.4.240. El Flyway original advertía al detectar una versión de H2 superior a su límite verificado, 2.3.232. Redgate cerró el caso en Flyway 13.12.0. El POM fija Flyway 13.13.0, conserva Spring Boot 4.0.10 y H2 2.4.240, y evita una conversión del archivo de auditoría. La inspección del JAR confirmó las dos versiones. Los logs del build y del arranque por HTTPS mostraron la aplicación de las cinco migraciones sin la advertencia. [BOM de Spring Boot](https://docs.spring.io/spring-boot/4.0/appendix/dependency-versions/coordinates.html) · [Caso de Flyway](https://github.com/flyway/flyway/issues/4272) · [Notas de Redgate](https://documentation.red-gate.com/flyway/release-notes-and-older-versions/release-notes-for-flyway-engine)

## Comandos y resultados

```powershell
$compose = @('--context', 'desktop-linux', 'compose', '-f', 'docker/compose/compose.yaml')
docker @compose config --quiet
docker @compose build
.\docker\scripts\start.ps1
docker @compose ps --all
docker @compose restart app
docker @compose up --wait
docker @compose exec -T app sha256sum /app/app.jar
```

Maven reportó **43 aprobadas y una omitida** sobre 44 casos. El caso condicionado de rendimiento requiere `UNIJUD_B08_RESULTS`. El cliente HTTPS verificó el certificado exportado, la UI, `401` anónimo, `200` después de iniciar sesión, denegaciones por rol y posesión, verificación del sobre, descarga con firma válida y pesquisa de auditoría. Durante la actualización se recuperó en el volumen existente un evento registrado antes del cambio. Tras reiniciar se recuperó el evento de la entrega firmada con el mismo ID. Los negativos de arranque se probaron con `docker run --rm --network none --read-only` y una bitácora sintética en `tmpfs`.

| Artefacto | SHA-256 |
| --- | --- |
| `/app/app.jar` | `c66a56ac063bf65eb925699739b6fae33b93b35f2440dd57695827c783b48b76` |
| `unijud-poc:local` | `539a9594b3165907168c68e27c548a16805440cbfd79140f291476f71a9dc5dd` |
| `docker/compose.yaml` | `e022d506262d4665a7927fadafd50c501b70ebd65569fa922f190bfa6016a26a` |
