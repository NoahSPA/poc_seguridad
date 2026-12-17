# ADR-008 · Prueba de posesión para la entrega de contenido

**Estado:** Aprobado · 16 de diciembre de 2026.

La PoC exige prueba de posesión Ed25519 en la descarga reservada y en la entrega excepcional de simulación. Las claves públicas X.509 SPKI se aprovisionan fuera de la API por identidad, en `POC_POSSESSION_<USUARIO>` con mayúsculas y guiones convertidos a guiones bajos. Las claves privadas quedan en el cliente. La sesión y la autorización por RIT siguen vigentes. Las operaciones de administración de grants conservan sesión, CSRF y autorización por rol, con refuerzo de identidad pendiente para el entorno compartido. [Algoritmos de firma de JCA](https://docs.oracle.com/en/java/javase/21/docs/specs/security/standard-names.html#signature-algorithms)

El cliente solicita un desafío con CSRF y el servidor emite un mensaje con nonce aleatorio de 256 bits, operación y RIT. La sesión autenticada y la identidad se conservan como parte del contexto servidor. Hay un desafío pendiente por sesión durante 60 segundos. Si la firma es válida, se consume bajo el mismo bloqueo que la verificación. Otro desafío sustituye al anterior. El cierre o la renovación de sesión invalida el contexto. La prueba acredita la posesión de la clave configurada en la PoC. El alta, origen y atestación de un autenticador WebAuthn quedan fuera de este mecanismo.

Las ventanas deslizantes son de un minuto y el presupuesto es por proceso y ruta. El login admite 20 solicitudes por minuto. Cada ruta de entrega, la verificación del sobre y la emisión de desafíos admiten 60 solicitudes por minuto. Los límites acotan el trabajo de verificación de firmas, descifrado y escritura de auditoría en loopback. Un entorno compartido requerirá límites distribuidos y segmentados por cliente autorizado.
