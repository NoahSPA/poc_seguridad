# Ayuda memoria navegable — presentación de seguridad


Los enlaces apuntan al archivo y línea donde conviene hacer zoom durante la demo.

## Cifrado en reposo

- [`EnvelopeCrypto.encrypt`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvelopeCrypto.java:42): genera la DEK, nonce, AAD y ciphertext.
- [`EnvelopeCrypto.decrypt`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvelopeCrypto.java:62): desenvuelve la DEK y descifra.
- [`EnvelopeCrypto.rewrap`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvelopeCrypto.java:72): cambia la envoltura de la DEK.
- [`EnvelopeCrypto.contentCipher`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvelopeCrypto.java:119): configura AES-GCM y AAD.
- [`EnvironmentKeyProvider.wrap`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvironmentKeyProvider.java:48): envuelve la DEK con la KEK.
- [`EnvironmentKeyProvider.unwrap`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvironmentKeyProvider.java:60): recupera la DEK.
- [`ReservadoOperativo.cifrar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java:26): cifra campos antes de persistir.
- [`ReservadoOperativo.abrir`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java:40): abre campos después de autorizar.

## Autorización

## PEP, PDP, PIP y PAP — cómo explicarlo con código

En esta PoC no todos los roles aparecen como clases con esas siglas. El PEP sí está
explícito; PDP, PIP y PAP se reparten entre el componente de autorización, el servicio
de negocio y el repositorio. La frase correcta es: “es una arquitectura de roles; no
necesariamente cuatro componentes independientes”.

- **PEP — Policy Enforcement Point:** punto que aplica la decisión. [`ModeloAuthorizationPep.decide`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloAuthorizationPep.java:40) rechaza sujeto no autenticado, contexto inválido o fallos de política.
- **PDP — Policy Decision Point:** punto que decide permitir o denegar. [`ModeloServicio.permitido`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1062) consulta al PEP y usa el resultado; [`AuthorizationPep.PepDecision`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/authorization/AuthorizationPep.java:26) transporta decisión, motivo, versión e identificador.
- **PIP — Policy Information Point:** fuente de atributos para decidir. [`ModeloRepositorio.identidad`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:32) lee la identidad y permisos vigentes; [`ModeloServicio.causaVisible`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:895) aporta el alcance de causa y [`ModeloRepositorio.reglaVigente`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:351) la vigencia del grant.
- **PAP — Policy Administration Point:** administración de política y concesiones. [`ModeloServicio.autorizar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:475) crea un grant con motivo y alcance; [`ModeloServicio.revocar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:532) lo invalida; [`ModeloRepositorio.autorizar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:366) y [`ModeloRepositorio.revocar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:386) persisten esos cambios.

### Enlaces directos para Cursor

Si este Markdown se abre en Codex y Cursor está instalado en el equipo, estos enlaces
usan el protocolo de Cursor y deberían abrir el archivo directamente en la línea indicada:

- [Abrir PEP en Cursor](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloAuthorizationPep.java:40)
- [Abrir decisión en Cursor](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1062)
- [Abrir PIP en Cursor](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:32)
- [Abrir PAP — autorizar en Cursor](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:475)
- [Abrir PAP — revocar en Cursor](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:532)

Si Cursor no se abre al hacer clic, Windows aún no tiene registrado el protocolo
`cursor://`; en ese caso se usa el enlace relativo anterior y `Ctrl+G` dentro del editor.

### Recorrido para mostrar en la demo

1. **Cliente:** solicita una operación HTTP.
2. **PEP:** [`ModeloServicio.permitido`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1062) deriva la decisión al componente de autorización.
3. **PDP:** [`ModeloAuthorizationPep.decide`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloAuthorizationPep.java:40) decide con la identidad vigente.
4. **PIP:** repositorio y servicio aportan identidad, permisos, causa, atributos y vigencia.
5. **PAP:** las operaciones de autorización y revocación cambian la política persistida.
6. **Auditoría:** [`AuditTrail.record`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/audit/AuditTrail.java:47) registra el resultado de la operación.

**Aclaración importante:** en la lámina, PDP representa la función de decisión; en el
código actual esa función se ejecuta principalmente entre `ModeloServicio.permitido`
y `ModeloAuthorizationPep.decide`, no en una clase llamada literalmente `PDP`.

### Deny by default

La solicitud se rechaza si no existe una autorización válida.

- [`ModeloServicio.exigir`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1047): exige identidad válida.
- [`ModeloServicio.permitido`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1062): comprueba el permiso efectivo.
- [`ModeloServicio.causaVisible`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:895): limita el acceso a la causa.

### Reevaluación por request

Cada llamada vuelve a evaluar sesión, permiso, recurso, vigencia y revocación.

- [`ModeloServicio.descargar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:345): autoriza antes de entregar.
- [`ModeloRepositorio.reglaVigente`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:351): consulta el estado actual del grant.
- [`ModeloServicio.causaVisible`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:895): aplica la decisión al recurso.

### Sin auto-otorgamiento

El actor se obtiene de la sesión; no se acepta que el cliente se declare administrador,
otorgante o beneficiario autorizado.

- [`ModeloServicio.autorizar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:475): inicia la concesión.
- [`ModeloServicio.causaAdministrable`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:908): exige capacidad administrativa.
- [`ModeloRepositorio.autorizar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:366): persiste otorgante y beneficiario.

### Revocación efectiva aunque el frontend no se actualice

El servidor registra la revocación y la próxima request deja de considerar vigente el
grant, aunque el navegador aún muestre un botón antiguo.

- [`ModeloServicio.revocar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:532): ejecuta la revocación.
- [`ModeloRepositorio.revocar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:386): marca la revocación en persistencia.
- [`ModeloRepositorio.reglaVigente`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:351): excluye grants vencidos o revocados.

## Frase de exposición

> “El frontend puede mostrar u ocultar opciones, pero no es la autoridad. Cada request
> vuelve al servidor, se evalúa contra el estado actual y solo entrega el recurso si la
> política, el permiso y la vigencia son válidos.”

## Cómo usar esta ficha

1. Abrir este archivo en el editor.
2. Hacer clic en el método que se quiere explicar.
3. Usar el número de línea para posicionarse y ampliar el código.
4. Mostrar primero la decisión de negocio en `ModeloServicio` y luego la implementación
   criptográfica o persistente correspondiente.

### Uso con Notepad++

Notepad++ no ejecuta enlaces Markdown ni comandos escritos dentro de este archivo.
Abre el archivo indicado desde el repositorio y usa `Ctrl+G` para saltar a la línea
que aparece después de `#L` en cada referencia.

Ejemplo: `ModeloAuthorizationPep.java#L40` significa abrir ese archivo y saltar a la línea 40.

