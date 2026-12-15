# Segregación propuesta para el laboratorio Oracle

El perfil `crypto-lab`, combinado con `oracle`, deshabilita Flyway en el proceso de aplicación y establece `CURRENT_SCHEMA=JUDICIAL_OWNER` para sus conexiones. El propietario del catálogo ejecuta Flyway como tarea de aprovisionamiento separada. El backend se conecta como `UNIJUD_APP` y recibe permisos explícitos por tabla mediante `10-judicial-runtime-grants.sql`. La identidad de aplicación no necesita cuota ni privilegios DDL sobre el catálogo.

Las migraciones V1–V6 siguen siendo la fuente de esquema y datos sintéticos. Flyway debe validar su historial y checksums antes de iniciar runtime. El script de grants debe ejecutarse con sesión de `JUDICIAL_OWNER` en `CRYPTOPDB` después de las migraciones. Oracle confirma DDL implícitamente, por lo que el orquestador debe detectar un aprovisionamiento parcial y reconciliarlo antes de continuar.

La migración V3 crea `DOCUMENTO_RESERVADO`, el almacén anterior. El perfil de laboratorio deshabilita su inicialización automática y no otorga acceso a esa tabla a `UNIJUD_APP`. Las rutas anteriores del controlador siguen registradas y la denegación por privilegios debe verificarse en integración. La ruta Transit usa `CRYPTO_OWNER.CRYPTO_DOCUMENTO` mediante sus permisos propios.

La creación y autenticación de `JUDICIAL_OWNER`, las cuentas de auditoría, los secretos y la ejecución de Flyway siguen pendientes. El perfil y los grants aún no se han ejecutado contra Oracle. La aceptación requiere comprobar autenticación, privilegios, idempotencia, auditoría, TLS y comportamiento del backend sin conceder permisos adicionales a runtime.
