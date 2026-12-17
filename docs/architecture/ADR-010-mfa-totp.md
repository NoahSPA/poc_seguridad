# ADR-010 · Segundo factor TOTP en el login local

**Estado:** Aprobado · 16 de diciembre de 2026.

11 de diciembre de 2026. Decisión de implementación de la PoC. No sustituye un IdP institucional.

El formulario de `POST /api/v1/sesion` exige, junto con la clave, un código TOTP de 6 dígitos (RFC 6238, HMAC-SHA1, periodo de 30 segundos). Spring Security solo abre la sesión si ambos factores son válidos. Un fallo de clave o de código responde `401` vacío. La ventana admite el paso anterior y el siguiente para tolerar un reloj desfasado, y el servidor rechaza la reutilización de un paso ya aceptado para esa cuenta.

Cada cuenta sintética tiene su secreto en `POC_*_TOTP_SECRET`, en Base32, de 128 a 512 bits, distinto del de las demás y fuera del repositorio. El arranque falla si una cuenta con clave no tiene secreto. El código vigente se obtiene con `scripts/totp-code.ps1` o con Microsoft Authenticator en «Otra cuenta», usando el mismo secreto, SHA1, 6 dígitos y 30 segundos. Esa alta es local en el teléfono y no abre sesión en Microsoft Entra. No hay recuperación ni federación.

El cálculo usa `Mac` de la plataforma. No se agregó una dependencia. El aviso de Spring Security sobre `UserDetailsService` queda en nivel de error porque el `DaoAuthenticationProvider` se instancia dentro del proveedor MFA y no debe aceptar la clave por sí solo.
