# ADR-016 — Contrato OpenAPI, runtime e inventario

## Estado
Aprobado para la PoC el 17 de diciembre de 2026 como mecanismo de contraste. No declara los controles de autorización verificados.

## Decisión
La fuente normativa del verificador es `docs/api/endpoints.approved.json`. `docs/api/INVENTARIO.md` permanece como narración. El runtime se lee con `RequestMappingHandlerMapping` sobre las instancias de los controladores y con las constantes de login, logout y estáticos de `SecurityConfiguration`. El OpenAPI 3.0.3 se escribe desde esas filas, sin ejemplos, secretos ni cuerpos de causa.

No se agrega `springdoc-openapi`. Un starter de documentación publicaría superficie HTTP adicional. Spring MVC ya registra las rutas y `anyRequest().denyAll()` sigue cerrando lo no enumerado. Las rutas `HISTORICO` y `CONDICIONAL` pueden faltar en un runtime sin ser error. Transit queda `CONDICIONAL` porque su bean depende de `unijud.transit.enabled`.

## Consecuencias
`scripts/verify-api-contract.ps1` sale distinto de cero si el comparador reporta `ERROR`. `mvn test` sin esa propiedad deja el reporte y no tumba la suite por divergencias de inventario. Las pruebas de autorización de Oracle no forman parte de este comando. La expiración de un grant tras un alta exitosa sigue bloqueada por el `503` ya registrado.
