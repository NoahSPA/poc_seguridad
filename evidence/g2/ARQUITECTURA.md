# G2 · Límites, dependencias e invariantes

El 11 de diciembre de 2026 a las 14:51:48 UTC, `mvn -B -ntp -f backend/pom.xml test` terminó con código 0. Surefire informó **72 pruebas, 0 fallos, 0 errores y 1 omitida**. Catorce de esas pruebas son `ModuleBoundariesTest`: trece reglas ArchUnit y la comprobación de que `documento_reservado` solo se nombra en el código de producción de `cryptography`. Se usó Windows 11 x64, Temurin 21.0.13.1, Maven 3.10.3, Spring Boot 4.0.10, JUnit Jupiter 6.0.3, ArchUnit 1.5.1 y el perfil `h2`.

El árbol evaluado parte del commit `43c74b8` y incluye cambios locales todavía sin commit. La prueba queda identificada por su propio contenido.

- `backend/src/test/java/cl/unijud/poc/architecture/ModuleBoundariesTest.java`, SHA-256 `5d2f81a7d64129088a9ffc067a45b8ec8084a99c10372b156e39f157f7d5fdd4`.
- Reporte Surefire `backend/target/surefire-reports/TEST-cl.unijud.poc.architecture.ModuleBoundariesTest.xml`, SHA-256 `daf0256c0c0082385c544e8c0769124039463390f5fcbb0dd6ec0d8d76b3622c`. Ese XML no está versionado.

## Qué quedó revisado

[ADR-011](../../docs/architecture/ADR-011-limites-de-modulos.md) fija seis módulos: `support`, `audit`, `authorization`, `cryptography`, `security` y `judicial`. Las reglas rechazan ciclos, el acceso del sobre a la política, el acceso del PDP al cifrado, el uso de `Cipher` o `KeyGenerator` fuera de `cryptography`, y el uso de `AuditStorage` fuera de auditoría y grants. Los tipos del sobre, de la KEK y del almacén de ciphertext permanecen con visibilidad de paquete.

Los flujos críticos y la prueba que cubre cada límite están en [DATA-FLOW.md](../../docs/architecture/DATA-FLOW.md). El comportamiento de denegación, fallo cerrado y confirmación de auditoría sigue en las pruebas SEC ya ejecutadas en esta misma suite. Esta corrida no las sustituye: las vuelve a ejecutar junto con las reglas nuevas.

## Límites que la prueba no cierra

Tres lecturas JDBC no crean dependencia de paquete y siguen dentro del módulo que las posee: el catálogo público, el perfil que habilita la revocación de sesiones y la referencia sintética de dispositivo. Ninguna abre el sobre.

ArchUnit 1.5.1 es dependencia solo de prueba. No entra en el JAR. El SBOM publicado antes de este corte no la incluye. La aprobación formal del equipo sigue abierta, igual que la integración E2E de Compose con Oracle. No hubo revisión independiente de este corte.
