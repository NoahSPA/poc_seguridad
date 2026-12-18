# E2E PDF — Oracle aislado

Fecha UTC: 2026-12-18T01:13:01Z  
PDF: `doc_ejemplos/documento de prueba.pdf`  
SHA-256: `8F5D54835D611966BE8E61FD7FC3214FF90FF15CA22DA9CCA547C284BB3A4E67`

## Resultado autorizado

`lector-civil` ejecutó el flujo contra el backend Docker conectado a Oracle:

- Carga multipart: **201**.
- Listado por `C-310-2026`: **200**.
- Descarga por identificador: **200**.
- Visualización protegida por separado: **200** (`DOCUMENTO_VISUALIZAR`).
- Hash del contenido descargado: coincide con el PDF original.
- Identificador generado: `ebb761fefe524bebaec04870893f4917`.

## Resultado no autorizado

`auditor-demo` repitió las mismas operaciones:

- Carga: **403**, cuerpo vacío.
- Listado: **403**, cuerpo vacío.
- Descarga: **403**, cuerpo vacío.
- Visualización: **403**, cuerpo vacío.

## Comando

`pwsh -NoProfile -File scripts/e2e-documento-pdf.ps1`

El detalle reproducible está en `resultado.json`. La prueba valida autorización por operación, persistencia cifrada y preservación byte a byte. La prueba visual desde el navegador queda separada porque el certificado HTTPS efímero fue regenerado al recrear el contenedor y requiere aceptación manual del certificado local.

## Repetición visual en navegador

Con `lector-civil` autenticado, la pantalla mostró:

- Carga: `Respuesta 201. PDF cifrado incorporado.`
- Listado: `Respuesta 200. Documentos listados.`
- Descarga: `Respuesta 200. Documento descargado.`

Con `auditor-demo` autenticado, la misma pantalla mostró:

- Carga: `Respuesta 403. Esta sesión no puede incorporar documentos.`
- Listado: `Respuesta 403. Esta sesión no puede listar documentos.`
- Descarga: `Respuesta 403. Esta sesión no puede descargar el documento.`

La prueba visual negativa específica del visor se repitió con `auditor-demo` el 2026-12-18 a las 22:05:32 hora local:

- Visualización: `Respuesta 403. Esta sesión no puede visualizar el documento.`
- Visor: no se construyó ningún elemento `object` ni `iframe`.
- Contenido: no se presentó PDF ni respuesta sensible en la interfaz.

No se presentó contenido ni identificador nuevo en las cuatro denegaciones. La descarga y la visualización son permisos distintos: `DOCUMENTO_DESCARGAR` entrega el contenido descargable y `DOCUMENTO_VISUALIZAR` entrega una representación Base64 consumida por el visor local. El visor genera un `blob:` local y no acepta una URL externa. La prueba visual autorizada fue repetida después de reconstruir `unijud-frontend:local`.
