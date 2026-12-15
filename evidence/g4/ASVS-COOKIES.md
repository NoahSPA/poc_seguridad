# T02 · Configuración de la cookie de sesión

El 11 de diciembre de 2026, el contraste entre el código, los requisitos y las pruebas verificó 3.3.1 a 3.3.4 para la cookie de sesión de la PoC. [OWASP ASVS 5.0.0 · V3.3](https://github.com/OWASP/ASVS/blob/v5.0.0/5.0/en/0x12-V3-Web-Frontend-Security.md#v33-cookie-setup)

| Requisito | Nivel | Resultado y evidencia |
| --- | --- | --- |
| 3.3.1 | 1 | **Cumple**. La cookie `__Host-UNIJUD` sale con `Secure` antes y después de autenticar. `sessionCookie` comprueba nombre y atributo en el encabezado de respuesta. |
| 3.3.2 | 2 | **Cumple**. `SameSite=Strict` es coherente con la pantalla y la API del mismo origen y el inicio por formulario local. `sessionCookie` comprueba el atributo y la guía documenta ese origen. |
| 3.3.3 | 2 | **Cumple**. `sessionCookie` comprueba el prefijo `__Host-`, `Path=/` y la ausencia de `Domain`. El alcance queda limitado al host emisor. |
| 3.3.4 | 2 | **Cumple**. `sessionCookie` comprueba `HttpOnly`. El login y la comprobación de sesión responden `204` vacío. La revisión de `SessionController` comprobó que el JSON de `/api/v1/csrf` expone el token CSRF y el nombre de su encabezado. El identificador de sesión lo emite Tomcat mediante `Set-Cookie`. La prueba de Chrome de SEC-002 observó que JavaScript de la página carece de acceso a la cookie. |

La corrida seleccionada también repitió 12.1.1. `TlsProtocolTest` comprobó que Tomcat permite exactamente TLS 1.2 y 1.3, negocia 1.3 cuando se ofrecen ambas versiones y permite un cliente limitado a 1.2. [Evaluación previa de 12.1.1](ASVS-EXACTOS.md) · [Chrome y SEC-002](../uc-01/SEC-002.md) · [Arranque HTTPS de G1](../g1/BUILD-ARRANQUE.md)

## Ejecución

De 18:32:27 a 18:32:57 UTC, en Windows x64, Temurin 21.0.13.1+2, Maven 3.10.3, Tomcat 11.0.27 y H2 de alcance `test`. Se copiaron `backend/pom.xml` y `backend/src` a un directorio aislado. Base `43c74b8dfd9f0c81fc44c44616fecc92356517bc` con cambios locales. El manifiesto de rutas relativas y SHA-256 del backend evaluado tiene SHA-256 `36d162e5b3fad93c66308d210641723fc65ed16fc5fae64243c6342e83904bc2`.

```powershell
mvn -B -ntp -f backend/pom.xml `
    '-Dtest=PublicCaseIntegrationTest#sec001RejectsPublicLookupWithoutSession+sec002ReturnsOnlyPublicFieldsForAuthenticatedRitLookup+rotatesSessionIdAndInvalidatesItOnLogout,TlsProtocolTest' `
    test
```

Salida `0`, cuatro pruebas aprobadas, cero fallos, errores u omisiones. Los casos `PublicCaseIntegrationTest` inspeccionan cabeceras con HTTP local y envío explícito de cookie. `TlsProtocolTest` usa el conector HTTPS real. Se conserva por separado la evidencia previa de navegador y queda pendiente el recorrido E2E del runtime Oracle. No hubo revisión independiente.
