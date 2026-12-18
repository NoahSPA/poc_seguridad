# Fixture documental para pruebas

El PDF entregado por el usuario fue revisado localmente y contiene datos personales y un identificador de transacción. No se copia al repositorio, no se carga en Oracle y no se expone en evidencias.

Se creó un fixture sintético equivalente para probar el ciclo documental de la PoC: cifrado, listado sin contenido, descarga autorizada, modificación y rechazo por autorización. El fixture reemplaza nombre, RUT, códigos, empresa, trayecto y monto por valores ficticios.

Se agregó `POST /api/v1/modelo/documentos/archivo` para recibir `multipart/form-data`. Valida MIME declarado, firma `%PDF-`, nombre sin rutas y tamaño máximo de 10 MiB; persiste el binario únicamente cifrado. La respuesta de alta no contiene el archivo.

El archivo de prueba en la raíz queda listo para la prueba manual desde la pantalla Documentos. La descarga existente continúa devolviendo la representación autorizada del contenido; falta una corrida con los contenedores reconstruidos para registrar el identificador y la respuesta.

La prueba Oracle `ModeloCasosTest.documentoCifradoYSuModificacion` usa `backend/src/test/resources/fixtures/comprobante-transaccion-sintetico.txt` y mantiene el contenido fuera de las respuestas de listado.
