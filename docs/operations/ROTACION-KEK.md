# Operación local del cifrado y rotación de KEK

## Prueba con fixtures en memoria

Ejecuta `.\scripts\start.ps1 -ReservedFixtures -EncryptedFixtures` con el Oracle aislado ya creado. Define las claves temporales de login y entra como `lector-civil`. En HTTPS local consulta `GET /api/v1/causas/reservadas/contenido/verificacion?rit=C-310-2026` con esa sesión. La API devuelve `204` vacío tras autenticar el documento en el servidor. La KEK sale de `.poc/docker-secrets/crypto/POC_KEK_V1`. El lanzador no genera una clave temporal.

Las variables `POC_KEK_V1`, `POC_KEK_V2` y equivalentes se aprovisionan fuera del repositorio. Cada una contiene 32 bytes aleatorios codificados Base64. `POC_ACTIVE_KEK_VERSION` elige el identificador de escritura. El operador custodia esas claves. Una clave nueva no se inventa para sembrar sobres en Oracle.

La base de demostración solo se carga con la aplicación en marcha y la KEK del archivo `POC_KEK_V1`. `ModeloCasosTest` no es esa carga: arranca otro proceso contra el mismo Oracle y cifra con una clave fija de prueba. Esas filas no las abre la aplicación. Después de esa prueba hay que vaciar las causas y volver a crearlas por la API.

## Rotación en una BD aislada persistente

1. Trabaja en una copia aislada y conserva un respaldo de la BD cifrada y una custodia externa de las versiones actuales. Confirma que cada versión es recuperable por el operador autorizado.
2. Aprovisiona una versión de número superior con material independiente. Mantén las claves anteriores disponibles en la fuente externa y configura la nueva versión en `POC_ACTIVE_KEK_VERSION`.
3. Con la PoC fuera de uso y la BD aislada configurada mediante `SPRING_DATASOURCE_URL`, activa `POC_CRYPTO_ROTATE_KEYS=true` solo para ese arranque. El mantenimiento selecciona los sobres de versión anterior, autentica cada documento y reemplaza la DEK envuelta y su versión. Conserva nonce, ciphertext y etiqueta. El comando de arranque es el habitual.
4. Verifica que cada fila use la versión objetivo y repite el descifrado autorizado. Al confirmar rotación y recuperación, quita la opción de mantenimiento. Conserva las versiones antiguas mientras sean necesarias para respaldos o reintentos.

Cada cambio de envoltura se aplica a la fila correspondiente. Una interrupción puede dejar temporalmente una mezcla de versiones válidas. Al restaurar las claves requeridas, repetir la rotación con la misma versión objetivo procesa las filas pendientes. Ante indisponibilidad de KEK, falta de integridad o versiones desconocidas, el acceso a contenido falla de forma cerrada. Una clave nueva no sustituye material perdido para los sobres antiguos.

Para auditar la prueba SEC-017, ejecuta `.\scripts\start.ps1 -BuildOnly`. La suite crea una cuenta separada con `SELECT` sobre `documento_reservado` por el tiempo de la prueba y la elimina al concluir. Esa suite no abre el listener de Oracle.
