# ADR-015 · Cortes verticales y Java 25

**Estado:** Aprobado · 16 de diciembre de 2026.

14 de diciembre de 2026. Decisión de la PoC. Cierra DA-03 para este repositorio. No adopta el arquetipo institucional ni cambia las prohibiciones de [ADR-011](ADR-011-limites-de-modulos.md).

## Decisión

La PoC sigue siendo un solo JAR, grupo `cl.unijud.poc`, Spring Boot 4.0.10 y Angular 22.3 empaquetado en el mismo origen. El lenguaje de compilación y el JDK de arranque local pasan a Java 25, build Temurin `25.0.5.1+2`.

El código se ordena como el arquetipo, sin adoptar su plataforma:

- `features/sesion`, `perfil`, `causa`, `documento`, `delegacion` y `auditoria` contienen el adaptador HTTP y, cuando la operación vive ahí, el caso de uso y el repositorio.
- `shareds/security`, `authorization`, `cryptography`, `audit`, `support` y `causa` conservan la sesión, la decisión, el sobre, la bitácora, el motor JDBC y el RIT que usan varios cortes.
- El front usa `core` y `features` con el router de Angular. No hay Native Federation ni paquetes `@unijud/*`.

Quedan fuera `unijud-lib-common`, Spring Boot 4.1, los módulos Maven `client` y `application`, RabbitMQ, ShedLock, workers y el cliente MAO. El paquete base no pasa a `cl.pjud.unijud.service`.

## Alternativa

Copiar el arquetipo completo: dos módulos Maven, librería padre institucional, mensajería y un microfrontend remoto. El plan vigente no tiene esa plataforma en disco ni una necesidad demostrada antes de la demo.

## Consecuencias

`ModuleBoundariesTest` comprueba los paquetes nuevos con las mismas prohibiciones: sin ciclos en `shareds`, sin dependencia entre cortes, y sin que política, sobre o bitácora conozcan el adaptador HTTP. Los controladores no abren el sobre ni nombran `AuditStorage`.

La imagen Docker declara las bases Temurin 25.0.5.1+2 por digest y no se reconstruyó en este corte. El gate G5 de la imagen anterior no cubre este JDK. El pin de `libc6=2.39-0ubuntu8.13` queda sin volver a comprobar contra esas bases.

La aprobación institucional del arquetipo sigue abierta.
