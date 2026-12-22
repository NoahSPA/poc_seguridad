# Ayuda memoria — presentación del Observatorio

---

# LÁMINA 1 · PROBLEMA Y OBJETIVOS

> **INICIO DE LA LÁMINA 1**

### Qué presenta esta lámina

Es el resumen general de la PoC y del concurso. En esta lámina explico qué queremos
demostrar y con qué condiciones trabajamos.

### Mensaje para exponer

“Esta PoC muestra seguridad aplicada, no solo cosas escritas en un documento. Lo que
decimos tiene que poder verse en el código, en las pruebas o en la evidencia. También
mostramos los riesgos que todavía quedan pendientes.”

### Qué demuestra la PoC

- **Seguridad aplicada:** controles que están implementados y que se pueden mostrar.
- **Código conectado con pruebas y evidencias:** poder mostrar dónde está cada control y cómo se probó.
- **Riesgos reconocidos:** mostrar lo que falta, sin decir que algo está listo si todavía no se verificó.
- **Datos e infraestructura controlados:** usamos datos sintéticos y un ambiente aislado.

### Contexto técnico que debo mencionar

- Oracle aislado para guardar los datos de la PoC.
- Frontend Angular 22.
- Backend Spring Boot 4.
- Datos exclusivamente sintéticos.

### Conceptos

- **Privilegios mínimos:** cada persona tiene solo los permisos que necesita.
- **Privilegios trazables:** podemos saber quién dio un permiso, para qué se usó y qué pasó.
- **Confianza cero:** no confiamos automáticamente en ningún componente. Cada solicitud se vuelve a validar en el servidor.

### Estrategias

- **Defensa en profundidad:** usamos varias protecciones. Si una falla, otra puede bloquear el acceso o dejar evidencia.
- **Cortes pequeños:** hacemos cambios chicos y los probamos antes de seguir. Así es más fácil encontrar los errores.
- **Riesgo explícito:** decimos claramente qué falta o qué puede fallar. No presentamos como verificado algo que todavía está pendiente.

### Qué no decir en esta lámina

- PEP, PDP, PIP y PAP los explico más adelante, en la lámina del modelo de seguridad.
- En esta lámina me quedo con el resumen general y no entro todavía en cada control.

### Frase de cierre

“La PoC busca mostrar controles reales, con código y pruebas, usando datos sintéticos
y un ambiente aislado. También deja claros los resultados y lo que todavía falta.”

---

# LÁMINA 2 · ALCANCE

> **INICIO DE LA LÁMINA 2**

### Cómo leer la lámina

La lámina separa el recorrido obligatorio del concurso de los casos adicionales.
Los siete casos obligatorios van en una columna vertical a la izquierda, numerados
del 1 al 7. Los casos restantes van a la derecha como opcionales: amplían la PoC,
pero no reemplazan ni alteran el recorrido obligatorio.

### Columna izquierda — recorrido obligatorio

1. **UC-01 — Consulta de causa:** consultar metadatos públicos con una sesión válida.
2. **UC-02 — Acceso por permiso y tribunal:** decidir el acceso considerando permiso, tribunal y regla.
3. **UC-03 — Documento del modelo:** guardar ciphertext y entregar el contenido solo después de autorizarlo.
4. **UC-04 — Simulación de acceso:** simular a otra cuenta sin saltar un DENY.
5. **UC-05 — Logout y vigencia del rol:** cerrar sesión y volver a leer el rol en cada request.
6. **UC-06 — Autorizar y revocar acceso:** otorgar y revocar un acceso temporal con alcance.
7. **UC-07 — Pesquisa del auditor:** filtrar eventos y registrar la propia consulta.

### Columna derecha — casos opcionales

1. **UC-08 — Alta de causa pública**
2. **UC-09 — Alta de causa reservada**
3. **UC-10 — Crear causa**
4. **UC-11 — Asignar rol**
5. **UC-12 — Asignar permiso**
6. **UC-13 — Modificar causa**
7. **UC-14 — Aplicar reserva**
8. **UC-15 — Levantar reserva**
9. **UC-16 — Consultar reglas**
10. **UC-17 — Cierre de sesión en el navegador**
11. **UC-18 — Alta y baja de usuario**
12. **UC-19 — Crear rol con permisos**

### Mensaje para exponer

“El núcleo demostrable de la PoC son UC-01 a UC-07. Los casos UC-08 a UC-19 están
visibles como ampliaciones opcionales: sirven para mostrar profundidad, pero no deben
confundirse con el alcance obligatorio.”

### Qué debo remarcar

- No presentar los casos opcionales como si fueran requisitos obligatorios.
- La columna izquierda responde al recorrido principal de la demostración.
- Cada caso debe conectarse después con su control, prueba, evidencia y estado real.

---

# LÁMINA 3 · ARQUITECTURA

> **INICIO DE LA LÁMINA 3**

### Mensaje central

“Es un monolito modular: Angular presenta la información, Spring Boot toma las
decisiones y la persistencia Oracle está aislada. La separación es interna por
responsabilidades, no una distribución artificial en múltiples servicios.”

### Puntos de la lámina

- **Angular presenta; Spring decide:** el frontend mejora la experiencia, pero el backend es la autoridad.
- **Sesión HttpOnly y autorización en cada API:** la sesión no queda expuesta al JavaScript de la página y cada endpoint vuelve a controlar el acceso.
- **Oracle aislado, cifrado en reposo y auditoría separada:** la base de datos de la PoC está aislada; los datos almacenados se protegen y la auditoría conserva su propio rastro.
- **Contrato:** el contrato API registra 47 rutas.

### Conceptos que debo explicar

- **Frontera de confianza:** delimita qué componente puede decidir y qué componente solo presenta o transporta información.
- **Monolito modular:** una aplicación desplegable como unidad, organizada internamente en módulos con responsabilidades separadas.
- **Cifrado en reposo:** protege los datos cuando están almacenados en la base, archivos o respaldos.
- **PEP/PDP:** se dejan para el glosario de la lámina; PEP aplica la decisión y PDP decide permitir o denegar.

### Estrategias y técnicas

- **Servidor como autoridad:** el cliente no puede otorgarse permisos ni reemplazar la decisión del backend.
- **Separación de canales:** cada canal cumple una función distinta; la presentación no decide, la API valida y la persistencia conserva el estado.
- **Dependencias justificadas:** cada dependencia externa debe tener un propósito definido, un límite y una razón para estar en la solución.
- **Cookie HttpOnly:** evita que el JavaScript acceda directamente a la cookie de sesión.
- **DTO mínimo:** la API devuelve solo los campos necesarios para la operación.
- **Oracle aislado:** reemplaza la referencia ambigua a H2 en esta lámina.

### Pendientes

- **Autorización end-to-end integrada:** significa validar identidad, permiso y recurso desde la entrada de la API hasta la operación final. No basta con ocultar un botón; también hay que dejar registrada la decisión. En la PoC, este recorrido todavía está pendiente de integrarse por completo.
- **KMS institucional:** falta integrar el servicio institucional de custodia y rotación de claves.

### Cómo mostrar la frontera de confianza en el código

La idea que debo explicar es: el cliente puede pedir una operación, pero no puede
decidir el permiso ni enviar su propia identidad como autoridad. El servidor vuelve a
validar antes de tocar el recurso.

1. **Entrada y seguridad HTTP:** [`SecurityConfiguration.publicLookupSecurity`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/security/SecurityConfiguration.java:135) configura qué rutas requieren autenticación y cómo se registra una denegación.
2. **Entrada del caso:** [`ModeloController.descargar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloController.java:110) recibe la solicitud y pasa el usuario autenticado al servicio.
3. **Identidad real del servidor:** [`ModeloServicio.exigir`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1047) busca la identidad usando el usuario de la sesión.
4. **Permiso efectivo:** [`ModeloServicio.permitido`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1062) consulta la decisión del componente de autorización.
5. **Alcance del recurso:** [`ModeloServicio.causaVisible`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:895) comprueba que la causa también sea visible para ese actor.

Frase simple para decir: “El frontend inicia la solicitud, pero la frontera de
confianza está en el servidor. Spring autentica, el servicio vuelve a validar y solo
después se consulta o entrega el recurso.”

### Preguntas que me pueden hacer sobre `publicLookupSecurity`

**¿Por qué el método es tan grande?**

Porque en esta PoC se dejó junta la configuración principal de seguridad: rutas,
autenticación, manejo de denegaciones, auditoría y algunos headers. Eso facilita ver
el recorrido completo en una demostración, aunque no es la mejor forma para crecer.

**¿Está mal que sea así?**

No necesariamente para una PoC. Es válido para mostrar el control completo, pero hay
que reconocer que el método tiene varias responsabilidades y puede volverse difícil de
mantener.

**¿Qué puede pasar si el sistema crece?**

El método puede seguir creciendo y hacerse más difícil de leer. También aumenta el
riesgo de mezclar reglas de rutas, sesión, headers y auditoría sin saber qué cambio
afecta a cada parte.

**¿Cómo lo separaríamos en una versión futura?**

Separaría la configuración en componentes más chicos: autorización de rutas,
configuración de sesión, manejo de errores, headers de seguridad y auditoría. Cada
parte tendría sus propias pruebas.

**¿Por qué no se separó ahora?**

Porque el objetivo de la PoC es demostrar el control de punta a punta. La separación
en componentes más chicos queda como una mejora de mantenibilidad, no como una excusa
para quitar controles.

**¿La frontera de confianza depende de este método?**

No solamente. Este método protege la entrada HTTP, pero la decisión importante se
vuelve a controlar en `ModeloServicio`, con `exigir`, `permitido` y `causaVisible`.
Aunque cambie la configuración HTTP, el dominio no debería confiar en datos enviados
por el cliente.

**Respuesta corta para exponer**

“El método es grande porque en esta PoC concentra el recorrido de seguridad para que
sea visible. Si esto creciera, lo separaríamos por responsabilidades y agregaríamos
pruebas por componente. La mejora pendiente es de organización y mantenimiento; no
implica sacar la validación del servidor.”

### Qué significa cada bloque del método

- **HTTP request:** reglas que indican qué solicitudes necesitan autenticación y cuáles se pueden atender sin sesión.
- **Session management:** cómo se crea, mantiene, limita y cierra la sesión del usuario.
- **Request cache:** guarda temporalmente una solicitud que llegó sin autenticación para poder retomarla después del login. En esta PoC hay que revisar que no se convierta en una forma de guardar datos sensibles.
- **Exception handling:** define qué respuesta se entrega cuando falta autenticación, el acceso está prohibido o ocurre un error. Normalmente se diferencia entre `401` y `403`.
- **Form login:** configura el ingreso con usuario, contraseña y, en esta PoC, el segundo factor que corresponda.
- **Logout:** invalida la sesión y elimina la cookie para que no pueda seguir usándose.
- **Headers:** agrega instrucciones de seguridad para el navegador, por ejemplo restricciones de contenido y transporte.
- **Add filter:** inserta un filtro propio dentro de la cadena de Spring Security para hacer una tarea transversal, como correlación, metadatos o protección antes de llegar al controlador.

**Forma simple de explicarlo:**

“Estos bloques no son ocho autorizaciones distintas. Son piezas de la cadena de
seguridad: la solicitud entra, se revisa la sesión, se manejan los errores, se define
el login y logout, se agregan headers y se incorporan filtros comunes.”

---

# LÁMINA 4 · MODELO DE SEGURIDAD

> **INICIO DE LA LÁMINA 4**

### Mensaje central

“El cliente no es la autoridad. La decisión de seguridad ocurre en el servidor. La
interfaz puede mostrar opciones, pero no puede darse permisos ni saltarse la API.”

### Puntos de la lámina

1. **Identidad + rol + atributos + recurso + contexto:** la decisión no depende de un solo dato. Se revisa quién pide, qué rol tiene, qué atributos aplican, qué recurso quiere usar y en qué contexto.
2. **Permiso efectivo = rol base + grants activos:** los permisos vienen del rol y de las concesiones vigentes. Un grant vencido o revocado no cuenta.
3. **Deny by default:** si no hay una autorización válida, se rechaza la solicitud.
4. **La UI no reemplaza al PEP:** ocultar un botón ayuda a la experiencia, pero el servidor debe volver a controlar la operación.

### Cómo mostrarlo en el código

- [`ModeloServicio.permitido`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1062): pide la decisión de autorización.
- [`ModeloAuthorizationPep.decide`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloAuthorizationPep.java:40): permite o deniega con la identidad actual.
- [`ModeloServicio.exigir`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1047): no acepta una identidad inventada por el cliente.
- [`ModeloServicio.causaVisible`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:895): comprueba que el recurso también corresponda al actor.
- [`ModeloRepositorio.reglaVigente`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:351): verifica si el grant sigue vigente.

### Cómo verifica los permisos paso a paso

1. El controlador toma el usuario de la sesión de Spring, no de un campo enviado por el cliente.
2. [`ModeloRepositorio.identidad`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:29) busca la cuenta activa, sus roles y permisos vigentes en la base. Excluye roles revocados, permisos vencidos y permisos inactivos.
3. [`ModeloAuthorizationPep.decide`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloAuthorizationPep.java:40) comprueba si el conjunto de permisos contiene la acción solicitada. Si no la contiene, devuelve una decisión denegada.
4. [`ModeloServicio.permitido`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1073) llama al PEP antes de ejecutar la operación.
5. Después el servicio revisa el recurso: tribunal, clasificación, causa visible, grant, vigencia y posible revocación.

Frase para explicar el código: “Primero se resuelve la identidad real desde la base;
después el PEP compara la acción con los permisos vigentes; y finalmente el servicio
comprueba que ese permiso también corresponda al recurso concreto.”

### Frase corta para exponer

“La UI puede orientar al usuario, pero la autoridad está en el servidor. En cada
solicitud se revisa la identidad, el permiso y el recurso; si falta una autorización
válida, se deniega.”

### IDOR: qué se implementó realmente

IDOR no es una función que usemos. Es un riesgo que la PoC busca evitar. El sistema
recibe identificadores de causas o documentos, pero no confía en ellos por sí solos.

El recorrido es:

1. El identificador llega al controlador.
2. El servicio valida el permiso del usuario.
3. Se comprueba que la causa o documento esté dentro del alcance permitido.
4. Se revisa que la regla siga vigente.
5. Si no corresponde, el servidor responde `403` y no entrega el recurso.

Para mostrar en Cursor:

- [`ModeloServicio.descargar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:345)
- [`ModeloServicio.visualizar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:387)
- [`ModeloServicio.causaVisible`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:895)
- [`ModeloServicio.permitido`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1062)
- [`ModeloRepositorio.reglaVigente`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:351)

Frase simple: “El sistema recibe identificadores, pero no confía en ellos. Los valida
contra el usuario, el recurso y la regla vigente para evitar un acceso IDOR.”

---

# LÁMINA 5 · AUTORIZACIÓN DINÁMICA

> **INICIO DE LA LÁMINA 5**

### Mensaje central

“Cada solicitud vuelve a revisar el estado actual del grant. La decisión no queda
guardada en el frontend.”

### Puntos de la lámina

1. **Delegación con causa, acción, TTL y motivo:** el acceso dice sobre qué causa se da, qué acción permite, cuándo empieza, cuándo termina y por qué se otorgó.
2. **Revocación efectiva:** el servidor marca la regla como revocada y la próxima solicitud deja de usarla, aunque el frontend todavía muestre la opción.
3. **Protección contra IDOR, BOLA y auto-otorgamiento.**
4. **Segundo camino que requiere unificación:** todavía conviven el PEP común y validaciones propias de `ModeloServicio` y algunos casos específicos. Falta llevar todos los endpoints al mismo contrato de autorización y probarlos juntos.

### CSRF: qué significa y cómo funciona

**CSRF** es una falsificación de petición. Puede pasar cuando el navegador ya tiene
una sesión válida y otra página intenta hacer una mutación usando esa cookie.

Para evitarlo, el servidor entrega un token CSRF y exige que vuelva en la petición de
mutación. La cookie demuestra la sesión; el token demuestra que la petición fue
iniciada desde la aplicación. Si falta o no coincide, la operación se rechaza antes
de ejecutar el cambio.

En esta PoC se aplica principalmente a login, logout y operaciones `POST`, `PUT` o
`DELETE`. No reemplaza la autorización: CSRF comprueba el origen de la petición y el
servidor todavía debe revisar identidad, permiso, recurso y vigencia.

Frase simple: “La cookie identifica la sesión, pero no alcanza. En las operaciones
que cambian datos también pedimos un token CSRF; si no viene correcto, la petición se
rechaza.”

Referencia para mostrar: [`SecurityConfiguration.publicLookupSecurity`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/security/SecurityConfiguration.java:135).

### Qué significa el punto 3

- **IDOR:** alguien cambia un identificador para intentar abrir un objeto que no le corresponde.
- **BOLA:** el usuario está autenticado, pero no tiene autorización sobre ese objeto concreto.
- **Auto-otorgamiento:** un usuario intenta asignarse a sí mismo un permiso o una delegación para saltarse la separación de funciones.

La protección consiste en validar el usuario del servidor, la acción, el recurso, el
alcance y la regla vigente. Si algo no corresponde, se deniega.

### Qué significa el segundo camino

No significa que haya dos permisos válidos que el usuario pueda elegir. Significa que
la autorización está repartida entre el PEP común y comprobaciones específicas del
modelo. Por ejemplo, `ModeloServicio.permitido` consulta el PEP, pero el servicio
también revisa causa visible, tribunal, clasificación y reglas `ALLOW` o `DENY`.

La mejora pendiente es unificar ese recorrido, migrar los endpoints restantes al
contrato común y probar de forma negativa que todos respondan igual ante IDOR, BOLA,
grants vencidos, revocados y auto-otorgamiento.

### Frase simple para exponer

“No basta con tener sesión. En cada request se vuelve a revisar si la persona puede
hacer esa acción sobre ese recurso. La PoC ya tiene controles, pero todavía hay que
unificar el camino común con las validaciones propias del modelo.”

### TTL y motivo/ticket

| Control | Vigencia o dato | Dónde verlo |
|---|---|---|
| Grant del modelo | El método recibe minutos, valida entre 1 y 1440 y calcula `inicio + minutos` | [`ModeloServicio.autorizar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:485) |
| Regla en la base | Se guarda `inicio` y `fin`; la consulta usa solo reglas no revocadas y dentro del intervalo | [`ModeloRepositorio.reglaVigente`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:351) |
| Sesión máxima | 8 horas por defecto | [`SecurityConfiguration.publicLookupSecurity`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/security/SecurityConfiguration.java:135) |
| Inactividad de sesión | 15 minutos por defecto | [`SecurityConfiguration.publicLookupSecurity`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/security/SecurityConfiguration.java:136) |
| Código TOTP | 30 segundos por período | [`Totp.PERIOD_SECONDS`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/security/Totp.java:13) |

**Ojo para la presentación:** la documentación ADR habla de delegaciones de 1 a 30
minutos, pero el código actual de `ModeloServicio` acepta hasta 1440. Es una diferencia
que conviene mencionar como pendiente de alinear, no ocultarla.

**Motivo/ticket:** el motivo explica por qué se necesita el acceso. El ticket es una
referencia de gestión que permite relacionar la autorización con una solicitud o caso.
No son lo mismo: el motivo explica; el ticket permite rastrear.

En el flujo actual del modelo se cifra y guarda el motivo. El ticket aparece en los
flujos de delegación documentados; cuando sea obligatorio, sirve como respaldo de la
aprobación y debe quedar asociado al evento.

### Cómo mostrar la autorización dinámica en el código

1. **La solicitud entra al servicio:** [`ModeloServicio.descargar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:345) recibe la operación y no entrega el contenido de inmediato.
2. **Se busca la identidad real:** [`ModeloServicio.exigir`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1047) usa la sesión del servidor.
3. **Se revisa el permiso:** [`ModeloServicio.permitido`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:1062) pide una decisión de autorización.
4. **Se valida el alcance:** [`ModeloServicio.causaVisible`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:895) comprueba que la causa corresponda al actor.
5. **Se revisa la vigencia:** [`ModeloRepositorio.reglaVigente`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:351) descarta reglas vencidas o revocadas.
6. **Se crea el grant:** [`ModeloServicio.autorizar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:485) valida duración, motivo, beneficiario y evita el auto-otorgamiento.
7. **Se revoca:** [`ModeloServicio.revocar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:542) cierra la regla y la siguiente request vuelve a evaluarla.

Frase simple: “La autorización no queda resuelta cuando el usuario inicia sesión.
Cada operación vuelve a revisar quién es, qué quiere hacer, sobre qué recurso y si la
regla sigue vigente.”

### Cómo funcionan las reglas de acceso en la base

La tabla principal es `regla_acceso`. Una fila representa una autorización o una
denegación para un usuario sobre una causa.

**Qué se guarda en la regla:**

- causa y usuario beneficiario;
- efecto: `ALLOW` o `DENY`;
- fecha de inicio y fecha de término;
- quién otorgó la regla;
- motivo cifrado;
- datos de revocación, si corresponde.

**Cómo se decide si está vigente:**

[`ModeloRepositorio.reglaVigente`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:351)
busca una fila que coincida con causa, usuario y efecto. Además exige:

- `revocado_en IS NULL`;
- `inicio <= ahora`;
- `fin IS NULL OR fin > ahora`.

Si no encuentra una fila válida, la regla no cuenta. Por eso una regla vencida o
revocada deja de autorizar aunque la fila siga en la base.

**Cómo se crea:**

[`ModeloServicio.autorizar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:475)
valida al otorgante, al beneficiario, la causa y el motivo. Luego
[`ModeloRepositorio.autorizar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:366)
inserta la fila con `ALLOW`, inicio, fin, otorgante y motivo cifrado.

**Cómo se revoca:**

[`ModeloServicio.revocar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:532)
comprueba que el actor pueda revocar. Después
[`ModeloRepositorio.revocar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:386)
actualiza `revocado_en` y `revocante`. No borra la fila: así queda la evidencia de
que la regla existió y quién la revocó.

**Frase para explicar la tabla:**

“La base no guarda solo si alguien tiene permiso. Guarda quién lo recibió, para qué
causa, desde cuándo, hasta cuándo, quién lo otorgó y si después fue revocado. En cada
request el servidor vuelve a consultar ese estado.”

### Causa, atributo y relación

Una **causa** es el recurso que se quiere proteger, no un atributo de la persona.
La relación con la persona se guarda en la regla de acceso:

`regla_acceso.id_causa` + `regla_acceso.id_usuario`

Esto significa: “este usuario tiene esta regla sobre esta causa”.

La causa sí puede tener atributos, por ejemplo tribunal, clasificación o estado. Esos
datos ayudan a tomar la decisión, pero no reemplazan la relación entre usuario y causa.

Frase simple: “La causa es el recurso; el usuario es quien pide; y la regla de acceso
es la relación que dice si ese usuario puede usar ese recurso.”

---

# LÁMINA 6 · INFORMACIÓN RESERVADA

> **INICIO DE LA LÁMINA 6**

### Qué debo explicar

El contenido reservado se cifra antes de guardarlo. La base no recibe el texto
original: guarda el ciphertext, el nonce, la DEK envuelta y sus versiones.

### Recorrido para mostrar en el código

1. [`ReservadoOperativo.cifrar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java:26): prepara el campo reservado.
2. [`EnvelopeCrypto.encrypt`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvelopeCrypto.java:42): genera la DEK y el nonce, y produce el ciphertext con AES-GCM.
3. [`EnvironmentKeyProvider.wrap`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvironmentKeyProvider.java:48): envuelve la DEK con la KEK, que queda fuera del código.
4. La aplicación persiste el sobre cifrado.
5. [`ReservadoOperativo.abrir`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java:40) y [`EnvelopeCrypto.decrypt`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvelopeCrypto.java:62): recuperan el contenido solo después de autorizar.

### Cómo abrir los métodos

Haz doble clic en el vínculo desde un editor que reconozca el protocolo `cursor://`.
Cursor debería abrir el archivo directamente en la línea indicada. Si no salta a la
línea, abre el archivo y usa **Ctrl+G** con ese número.

### Frase para exponer

“El dato se cifra antes de llegar a la base. La base ve un sobre cifrado, no el texto
reservado. Si falla la autorización, la clave o la integridad, el dato no se entrega.”

### OpenBao Transit: qué es y dónde aparece

OpenBao Transit es un motor para hacer operaciones de claves sin entregar la KEK a
la aplicación. Se usa para generar una DEK, desenvolverla para un descifrado autorizado
y reenvolverla cuando cambia la versión de la KEK. Se llama Transit porque ofrece un
servicio de criptografía sobre datos y claves, sin ser el lugar donde se guarda el
documento de negocio.

En esta PoC hay que distinguir dos caminos:

- El flujo local usa `ReservadoOperativo` → `EnvelopeCrypto` → `EnvironmentKeyProvider`.
  Ahí la KEK sale de configuración externa y el código local hace AES-GCM.
- El vertical Transit preparado usa `TransitEnvelope` y `OpenBaoTransit`. No debo decir
  que OpenBao ya gobierna el flujo local de `ReservadoOperativo`; es una integración
  separada y su activación operativa sigue siendo un pendiente.

### Métodos para mostrar en Cursor

- [`ReservadoOperativo.cifrar`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java:26) llama a `EnvelopeCrypto.encrypt`.
- [`EnvelopeCrypto.encrypt`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvelopeCrypto.java:42) genera la DEK local, crea el nonce y cifra con AES-GCM.
- [`ReservadoOperativo.abrir`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java:40) llama a `EnvelopeCrypto.decrypt` después de autorizar.
- [`EnvelopeCrypto.decrypt`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvelopeCrypto.java:62) desenvuelve la DEK y verifica la integridad.
- [`TransitEnvelope.encrypt`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/transit/TransitEnvelope.java:45) usa `OpenBaoTransit.generate` para obtener la DEK.
- [`TransitEnvelope.decrypt`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/transit/TransitEnvelope.java:72) usa `OpenBaoTransit.unwrap` y después descifra con AES-GCM.
- [`TransitDocumentStore.persist`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/transit/TransitDocumentStore.java:134) llama a `TransitEnvelope.encrypt` al guardar.
- [`TransitDocumentStore.read`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/cryptography/transit/TransitDocumentStore.java:92) llama a `TransitEnvelope.decrypt` al leer.

---

# LÁMINA 7 · AUDITORÍA

> **INICIO DE LA LÁMINA 7**

### Qué debo explicar

La auditoría registra lo que pasó en el servidor: quién hizo la acción, sobre qué
recurso, con qué resultado y cuándo. No depende de que el frontend muestre o esconda
un botón.

### Qué debo mostrar

- Actor, sesión, acción, recurso, resultado, IP, dispositivo y fecha UTC.
- Un acceso autorizado y una denegación.
- La pesquisa con `auditor-demo`.
- Que la propia consulta de auditoría también queda registrada.

### Frase para exponer

“La auditoría permite reconstruir la decisión. Primero se registra el evento y luego,
cuando corresponde, se libera el contenido reservado. Así queda evidencia de accesos
permitidos y rechazados.”

### Enlace con la lámina 8

La lámina 8 usa esta evidencia para cerrar los casos UC-01 a UC-07: primero se
demuestra el caso y después se revisa el evento que dejó en la auditoría.

---

# LÁMINA 8 · CASOS DE USO — PAUTA DE DEMOSTRACIÓN

> **INICIO DE LA LÁMINA 8**

La lámina 2 declara el alcance. Aquí muestro cómo pruebo los siete casos obligatorios:

| Caso | Usuario | Qué hago y qué espero ver |
|---|---|---|
| UC-01 | `consulta-demo` | Consulto una causa pública y veo solo datos permitidos. |
| UC-02 | `consulta-demo` → `lector-civil` | Primero denegación; después acceso por permiso y tribunal. |
| UC-03 | `lector-civil` | Documento reservado autorizado, descifrado y auditado. |
| UC-04 | `soporte-demo` + `admin-demo` | Sin grant se deniega; con grant vigente se entrega el adjunto sintético. |
| UC-05 | `lector-civil` | Cierro sesión y repito: la nueva petición no conserva acceso. |
| UC-06 | `lector-civil` → `consulta-demo` | Creo el grant, pruebo, revoco y muestro la denegación posterior. |
| UC-07 | `auditor-demo` | Pesquiso los eventos y muestro que la propia pesquisa queda auditada. |

Frase para exponer: “La lámina 2 dice qué casos están dentro del alcance. En esta
lámina muestro qué usuario uso, qué operación hago, qué decide el servidor y qué
evidencia queda.”

---

# LÁMINAS 9 A 11 · EVIDENCIA, RENDIMIENTO Y MADUREZ

### Lámina 9 — Evidencia

Aquí no quiero leer teoría. Quiero mostrar cuántas pruebas se hicieron y qué aprendí.
Lo positivo es que los controles críticos se pueden recorrer y dejan trazabilidad.
Lo negativo es que algunas evidencias son históricas o todavía no cubren todo el
árbol actual. La lección es que “implementado” no significa automáticamente
“verificado”.

### Lámina 10 — Rendimiento

Mostrar algunos valores capturados: consulta pública entre 2.779 y 3.772 ms de p95
por lote; consulta reservada entre 49.542 y 240.601 ms; autorización 13,03 ms y
auditoría 16,13 ms en la corrida optimizada. Aclarar que son valores de una corrida
concreta y que falta ampliar la carga a 25 y 50 sesiones.

### Lámina 11 — Madurez

Lo logrado: sesión, autorización por solicitud, grants, cifrado, auditoría y medición.
Lo que sigue: unificar PEP/PDP, integrar IdP y KMS, cerrar pruebas E2E, repetir las
evidencias después de cada cambio, probar recuperación y medir más carga.

Frase simple: “La PoC deja una base demostrable. El siguiente paso es consolidarla,
medirla con más carga y cerrar las integraciones y evidencias pendientes.”

### Queries y referencias para mostrar

- **Consulta 10** de [`QUERIES-MODELO-SEGURIDAD.sql`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/docs/operations/ayuda-memoria-presentacion/QUERIES-MODELO-SEGURIDAD.sql:153): muestra actor, acción, recurso, resultado, IP, dispositivo, agente, request ID y fecha. La sesión se valida al registrar, pero hoy no tiene una columna propia persistida.
- **Consulta 11:** comprueba que `auditor-demo` tiene activo el permiso `AUDITORIA_CONSULTAR`.
- **Consulta 12:** muestra que `AUDIT_QUERY_EXECUTED` también queda registrado.

Referencias de código: [`AuditTrail.record`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/audit/AuditTrail.java:58), [`AuditTrail.maySearch`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/audit/AuditTrail.java:134), [`AuditTrail.search`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/shareds/audit/AuditTrail.java:146) y [`AuditSearchController.search`](cursor://file/C:/Projects/CAPJ/PoC_Seguridad/backend/src/main/java/cl/unijud/poc/features/auditoria/controllers/AuditSearchController.java:36).
