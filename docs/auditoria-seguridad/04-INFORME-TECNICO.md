# Informe técnico

## Arquitectura

El plan describe un PEP y un PDP únicos. `features/modelo` decide permisos, tribunal y reglas en `ModeloServicio` y abre el sobre en el mismo servicio. La seguridad de ese canal no depende del flujo que ya condiciona la entrega a la bitácora. Eso es una frontera de confianza duplicada.

## Identidad y sesión

El diseño aprobado (cookie HttpOnly, sesión opaca, CSRF) permanece en la configuración histórica. Esta pasada no capturó `Set-Cookie` ni recorrió el login. Queda NO VERIFICADO en el árbol vigente.

## Autorización judicial

`descargar` exige `DOCUMENTO_DESCARGAR` y `puedeVer` antes de abrir el contenido. Esa comprobación es de servidor. No sustituye la auditoría ni un AAD que identifique el documento. Listar no devuelve el blob. No se probó el mismo criterio en exportaciones, cachés o errores del modelo.

## Criptografía

`crearDocumento` usa `reservado.cifrar("contenido:" + rit)`. El probe acepta reutilizar ese contexto entre documentos o versiones de la misma causa y rechaza otra causa y un bit flip. `nuevaVersionDocumento` escribe `version_clave` desde `actual.versionClave()` aunque el servicio haya cifrado con la clave activa. Rotación, recifrado y recuperación siguen siendo operaciones distintas; solo la primera está insinuada en el código y sale mal etiquetada.

## Oracle

Las sentencias leídas usan parámetros con nombre. No se releyó el conjunto de grants del PDB. SEC-3002: la prueba de integración apunta al PDB compartido.

## Frontend, suministro, contenedores

Sin recorrido de navegador. G5 publicado no cubre, según el propio plan, la imagen Temurin 25 actual. La app en Compose no declara cuotas (SEC-3003). Aceptable como límite de laboratorio si se declara; no como patrón productivo.

## Auditoría

Ausencia de llamadas de bitácora en `features/modelo`, confirmada por búsqueda. El fallo de auditoría no puede cerrar un flujo que no la invoca.
