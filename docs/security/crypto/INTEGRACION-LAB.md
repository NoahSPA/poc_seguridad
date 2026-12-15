# Integración aislada de Spring Boot, CRYPTOPDB y OpenBao Agent

## Preparación y ejecución

El ensayo requiere Docker Desktop Linux, PowerShell 7.4+, el JDK Temurin 25 del proyecto y el JAR empaquetado del backend. Usa la imagen local `unijud-poc:local` y la imagen OpenBao 2.7.3 fijada en el script. El contenedor Oracle requerido es `unijud-crypto-oracle-20261213`, con DBID `2645338438`, PDB `CRYPTOPDB`, red `none` y cero puertos publicados. El laboratorio debe estar aprovisionado y tener el gate `CLOSED` en secuencia cero. [Aprovisionamiento del laboratorio](APROVISIONAMIENTO-LAB.md)

Desde la raíz del repositorio, ejecutar en una consola con acceso a Docker:

```powershell
./scripts/test-crypto-agents-oracle.ps1
```

El script acepta las rutas `-CredentialDirectory`, `-Jar` y `-JavaHome` si difieren de las predeterminadas. El lanzador monta en lectura únicamente los tres archivos de identidad runtime requeridos para Oracle. Los contenedores temporales comparten el espacio de red de la Oracle aislada y se comunican por loopback. Spring Boot y OpenBao usan TLS con confianza explícita en certificados efímeros del ensayo. Agent escribe el token con permisos de grupo, con un UID distinto al backend. El inbox, RoleID y credenciales del emisor quedan en el contenedor de OpenBao. La configuración apunta a un manifiesto deliberadamente ausente.

## Qué demuestra

El cliente de prueba realiza login TOTP, consulta tokens CSRF, presenta Fetch Metadata del mismo origen y firma el desafío Ed25519 del dispositivo de prueba. Comprueba el JDBC de Spring Boot como `UNIJUD_APP` en el esquema `JUDICIAL_OWNER`. La ruta protegida rechaza el acceso anónimo y la falta de prueba. Confirma el estado 404 para la lectura autorizada de una versión que todavía no existe.

El primer POST protegido se rechaza con 503 y su decisión previa de escritura queda en bitácora. El segundo POST se realiza después de cerrar el pool de escritura de auditoría solo en el proceso de prueba. Debe devolver 503 vacío y no debe aparecer un evento `WRITE_AUTHORIZED` para esa solicitud. El arnés verifica el gate y las filas protegidas antes y después de ejecutar.

El cliente Transit inyectado por Spring solicita una DEK de prueba y comprueba su desenvoltura en memoria con el token AppRole de Agent. El sink reside en un volumen temporal Linux respaldado por tmpfs, que solo Agent puede modificar. El TTL inicial es de 20 segundos y el máximo de 50 segundos. El cliente verifica que el mismo token es válido más allá del TTL inicial, que el token expirado produce un error de identidad y que una nueva entrega envuelta permite operar en el mismo JVM. Los canarios de Transit son sintéticos y se limpian al terminar.

No se emite un manifiesto de activación ni se añade un documento protegido. El caso positivo de escritura o entrega de contenido, el quiebre de red del gestor o de Oracle, el publicador institucional y la recuperación coordinada se verifican en sus respectivos ensayos. Los eventos sintéticos de auditoría permanecen como registros append-only del laboratorio. El arnés elimina certificados privados, archivos de sesión del ensayo y su contenedor desechable. [Evidencia de integración](../../../evidence/crypto/oracle/spring-agent-oracle-2026-12-15.json)
