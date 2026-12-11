# Operación local del cifrado y rotación de KEK

## Prueba con fixtures en memoria

Ejecuta `.\scripts\start.ps1 -ReservedFixtures -EncryptedFixtures`. Define las claves temporales de login y entra como `lector-civil`. En HTTPS local consulta `GET /api/v1/causas/reservadas/contenido/verificacion?rit=C-310-2026` con esa sesión. La API devuelve `204` vacío tras autenticar el documento en el servidor. El arranque por defecto genera una KEK temporal de 32 bytes para `V1` si el operador no ha configurado una, y usa H2 en memoria. Las siguientes ejecuciones pueden generar otros fixtures y otras claves.

Las variables `POC_KEK_V1`, `POC_KEK_V2` y equivalentes se aprovisionan fuera del repositorio. Cada una contiene 32 bytes aleatorios codificados Base64. `POC_ACTIVE_KEK_VERSION` elige el identificador de escritura. El arranque consulta las variables existentes antes de generar una clave para la BD en memoria. La aplicación verifica la URL JDBC efectiva antes de usar una clave generada automáticamente para sembrar o rotar sobres. El operador de un entorno persistente proporciona y custodia las claves requeridas.

## Rotación en una BD aislada persistente

1. Trabaja en una copia aislada y conserva un respaldo de la BD cifrada y una custodia externa de las versiones actuales. Confirma que cada versión es recuperable por el operador autorizado.
2. Aprovisiona una versión de número superior con material independiente. Mantén las claves anteriores disponibles en la fuente externa y configura la nueva versión en `POC_ACTIVE_KEK_VERSION`.
3. Con la PoC fuera de uso y la BD aislada configurada mediante `SPRING_DATASOURCE_URL`, activa `POC_CRYPTO_ROTATE_KEYS=true` solo para ese arranque. El mantenimiento selecciona los sobres de versión anterior, autentica cada documento y reemplaza la DEK envuelta y su versión. Conserva nonce, ciphertext y etiqueta. El comando de arranque es el habitual.
4. Verifica que cada fila use la versión objetivo y repite el descifrado autorizado. Al confirmar rotación y recuperación, quita la opción de mantenimiento. Conserva las versiones antiguas mientras sean necesarias para respaldos o reintentos.

Cada cambio de envoltura se aplica a la fila correspondiente. Una interrupción puede dejar temporalmente una mezcla de versiones válidas. Al restaurar las claves requeridas, repetir la rotación con la misma versión objetivo procesa las filas pendientes. Ante indisponibilidad de KEK, falta de integridad o versiones desconocidas, el acceso a contenido falla de forma cerrada. Una clave nueva no sustituye material perdido para los sobres antiguos.

Para auditar la prueba SEC-017, ejecuta `.\scripts\start.ps1 -BuildOnly`. La suite crea una cuenta separada con `SELECT` sobre `documento_reservado` por el tiempo de la prueba y la elimina al concluir. La PoC conserva H2 embebida. La demostración de acceso al sobre no requiere abrir la consola H2 a red.
