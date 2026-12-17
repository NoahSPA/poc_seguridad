# ADR-004 · Envelope AES-GCM para documentos reservados

**Estado:** Aprobado · 16 de diciembre de 2026.

Decisión aplicada al corte criptográfico de UC-03 del 10 de diciembre de 2026. El alcance de ejecución es una PoC aislada con documentos sintéticos.

## Formato

Cada objeto de la PoC se identifica por el par RIT y versión de contenido. Para cada creación se genera una DEK aleatoria AES de 256 bits y un nonce de 96 bits. La DEK cifra una única versión mediante `AES/GCM/NoPadding`, con etiqueta de 128 bits. JCA produce el ciphertext y la etiqueta como un solo bloque. La AAD v1 codifica en UTF-8 el literal `unijud:documento-reservado:1`, el RIT canónico y la versión de contenido decimal, separados por saltos de línea `LF`. El cifrado y el descifrado usan el mismo contexto. [NIST SP 800-38D](https://csrc.nist.gov/pubs/sp/800/38/d/final) · [Algoritmos estándar de Java 21](https://docs.oracle.com/en/java/javase/21/docs/specs/security/standard-names.html)

La DEK se envuelve con AES-KW de 256 bits mediante `AES_256/KW/NoPadding`. H2 conserva RIT, versión de contenido, versión de AAD, versión de KEK, nonce, DEK envuelta y ciphertext con etiqueta. La KEK se obtiene por versión mediante `KeyProvider`, con variables de entorno para el proveedor local. La interfaz permite reemplazar ese proveedor por KMS/HSM. Las versiones de KEK se pueden cambiar envolviendo otra vez la misma DEK, previa verificación de integridad de cada sobre. [NIST SP 800-38F](https://csrc.nist.gov/pubs/sp/800/38/f/final) · [Separación de claves recomendada por OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Cryptographic_Storage_Cheat_Sheet.html)

## Flujo y alcance

Spring Security exige sesión. La API resuelve el permiso por rol y tribunal antes de buscar y descifrar el sobre. Se autentica el contenido completo con `doFinal`, se limpia el búfer devuelto y la API responde `204` vacío. La falta de KEK, el sobre inválido y el fallo de autenticación GCM devuelven `503` vacío. La ruta solo comprueba el descifrado. La entrega a un cliente permanece vinculada a B05 y SEC-024, que exigen auditoría durable previa.

Los fixtures se generan en memoria y se guardan cifrados. H2 en memoria y la KEK de una ejecución permiten repetir la PoC con claves nuevas. La pérdida de una KEK para datos persistentes implica pérdida de acceso, salvo que se recupere esa misma versión desde su custodia autorizada. La separación protege frente a lectura de BD sin claves. El acceso al proceso anfitrión o al proveedor de claves pertenece a otra frontera de confianza. La decisión de persistencia, custodia operativa y manejo de incidentes queda en DA-02 y DA-07. [Operación y rotación](../operations/ROTACION-KEK.md)
