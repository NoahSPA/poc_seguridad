# Contrato de identidad OpenBao Transit

## Estado y límites

La PoC entregaba la identidad a Java mediante un archivo reemplazable. El inventario encontró la lectura del archivo y el AppRole documentado, con SecretID individual de 5 minutos y un uso, token service renovable de 5 minutos, máximo de 15 minutos y política default excluida. La renovación y el suministro de un SecretID nuevo requieren procesos externos a Java. El cambio incorpora una configuración para OpenBao Agent y un publicador delegado.

El ensayo aislado con OpenBao 2.7.3, TLS y TTL abreviados verificó login, uso único, permisos del archivo, renovación después del TTL inicial, rechazo del token anterior tras expirar y reautenticación en el mismo proceso Agent. El ensayo emitió la respuesta envuelta mediante el CLI. Quedan pendientes la ejecución del publicador PowerShell en Linux, el proveedor institucional del emisor y la ejecución Spring Boot, Agent y OpenBao en la misma topología operativa. [Evidencia de identidad y respaldo](../../../evidence/crypto/openbao/identity-and-snapshot-hardening.json)

## Responsabilidades

| Componente | Material y acceso |
|---|---|
| Controlador de identidad | Autentica a la instancia operativa, rota la credencial del emisor y autoriza la entrega por instancia |
| Publicador | Lee una credencial efímera con solo la política de emisión del AppRole. Solicita un SecretID con un wrapping token de 60 segundos y lo entrega al inbox privado |
| OpenBao Agent | Lee el RoleID y el wrapping token, verifica su ruta de creación, consume el SecretID y renueva su token hasta el límite del servidor |
| Spring Boot | Lee el único archivo del sink al enviar solicitudes. Consume el token de aplicación con las ACL de Transit |
| Administrador delegado | Vincula las políticas, verifica capacidades y revoca mediante accessor cuando corresponda |

El emisor publica en el mismo directorio y cambia de nombre de forma atómica. Ejecutar una sola instancia de publicador por inbox cada 15 segundos bajo el supervisor operativo. El publicador conserva un archivo existente durante 35 segundos y solicita otro al consumirse o al alcanzar esa antigüedad. El runtime necesita hora sincronizada. Un canje o reemplazo simultáneo puede producir una entrega perdida. El siguiente ciclo la repone y las solicitudes con credenciales vencidas fallan cerradas durante el intervalo. El publicador necesita una credencial vigente provista por la identidad delegada y una ruta de entrega protegida por instancia. La PoC no dispone aún de integración verificada con un proveedor institucional que autentique al emisor.

Para usar Auto-Auth, los tokens service requieren usos ilimitados durante su TTL, con 'token_num_uses=0'. El SecretID sigue siendo de un uso. 'token_explicit_max_ttl=15m' fija el tope superior para el ensayo de producción, sujeto a la revisión de la política efectiva del mount. Tras el límite, Agent vuelve a autenticarse con un SecretID nuevo. El lector observa el nuevo inode en la solicitud siguiente. La prueba de expiración debe capturar el resultado de una solicitud con el token anterior dentro del mismo proceso y descartar su valor después. [Auto-Auth](https://openbao.org/docs/agent-and-proxy/autoauth/) · [AppRole Auto-Auth](https://openbao.org/docs/agent-and-proxy/autoauth/methods/approle/) · [File sink](https://openbao.org/docs/agent-and-proxy/autoauth/sinks/file/)

## Montajes y TLS

En Linux, el operador prepara un tmpfs de tamaño limitado, con swap deshabilitado o cifrado. Monta en lectura el RoleID y la CA en Agent, y en escritura el inbox y el sink. El inbox debe quedar bajo una identidad dedicada con modo `0700` y ser accesible al publicador y Agent. Mantener la credencial del emisor en un espacio que se monte exclusivamente en el publicador. Para el sink, asignar un grupo exclusivo de lectura para Java. El directorio necesita acceso de recorrido para ese grupo y permiso de escritura exclusivo de Agent. Iniciar Agent con `umask 027` y su grupo primario exclusivo del sink. La configuración usa el entero decimal 416 para solicitar el modo octal `0640` en OpenBao 2.7.3. Una umask más restrictiva puede eliminar el acceso del grupo. Montar el directorio del sink en modo solo lectura en Java, pues un montaje del archivo individual conservaría el inode viejo tras el reemplazo. Configurar `unijud.transit.token` a la ruta de ese archivo y `unijud.transit.ca` al certificado público. Probar modos efectivos y reemplazo atómico dentro del host o la VM antes de exponer el servicio. Un tmpfs de un contenedor Docker no se comparte automáticamente con los demás. El diseño usa un área efímera compartida aprovisionada por el operador en Linux y montajes separados por proceso.

El supervisor ejecuta el publicador como proceso independiente y mantiene la identidad emisora fuera del montaje de Agent:

```powershell
./infra/crypto-poc/scripts/publish-app-secret-id.ps1 -Origin https://openbao:8200 `
  -CaFile $caPublica -IssuerTokenFile $archivoPrivado -InboxDirectory $inboxPrivado
```

El proceso Agent recibe el HCL versionado en un montaje de solo lectura:

```sh
umask 027
exec bao agent -config=/config/app-agent.hcl
```

En Docker Desktop, el perfil interno requiere un tmpfs realmente compartido desde la VM Linux o el entorno operativo que hospeda ambos procesos. Una carpeta bind de Windows con DACL cerrada, en volumen cifrado, es una alternativa con persistencia de disco explícita. El nombre 'openbao' está en el certificado interno y se utiliza solamente en la red criptográfica. Un Java local en Windows requiere un túnel autorizado con resolución al nombre del SAN y certificado vigente o un ingreso TLS privado con DNS y certificado correspondiente. La conectividad local al clúster actual sigue pendiente. El modo Docker del script de respaldo usa un ejecutor efímero en esa red.

El publicador valida la cadena y nombre TLS contra la CA privada suministrada. La PoC usa una CA sin CRL/OCSP operativo. Una plataforma compartida debe tratar la revocación de certificados como parte de su PKI. Proteger los procesos de captura de heap, entorno y diagnóstico. Los clientes gestionados pueden retener copias transitorias de valores en memoria. La limpieza de arreglos propios reduce su vida útil y las cadenas inmutables quedan sujetas al recolector.

## ACL de renovación y revocación

- 'auth/token/renew-self' permite exclusivamente la renovación automática. La política separada se activa tras observar la renovación y comprobar el límite de vida en una prueba de contrato.
- 'auth/token/lookup-self' queda fuera del token de aplicación. Las pruebas consultan el estado desde una identidad administrativa temporal con permisos preexistentes o verifican un canario permitido antes y después del TTL.
- 'auth/token/revoke-self' queda fuera de la aplicación. La respuesta a incidentes revoca el accessor con una identidad operativa delegada. Para respaldo se propone el permiso separado de auto-revocación, limitado al token de la operación.
- La política del emisor obliga a envolver las respuestas y limita el TTL del wrapping. Carece de acceso a Transit, otros AppRoles, tokens y custodia.

## Aceptación operativa

Registrar por instancia hora UTC, revisión, versión OpenBao, tipo de solicitud y resultado, sin cabeceras, cuerpos ni credenciales. Comprobar login, rechazo al reutilizar SecretID, renovación con el mismo token, reemplazo tras el máximo sin reiniciar Java, expiración del anterior, denegación ante emisor caído o archivo ausente, rechazo TLS por CA o SAN incorrecto y recuperación tras una entrega nueva. El token root de la ceremonia permanece fuera de las rutas de ejecución de aplicación y no se revoca antes de verificar administración delegada. [TTL y response wrapping](https://openbao.org/docs/concepts/policies/#required-response-wrapping-ttls)
