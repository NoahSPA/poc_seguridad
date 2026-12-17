# ADR-001 · Arranque local de la consulta pública

**Estado:** Aprobado · 16 de diciembre de 2026.

10 de diciembre de 2026. Decisión aplicada en la estructura inicial.

## Contexto

La carpeta de trabajo parte de documentación. El plan propone Compose, H2 persistente y una primera consulta autenticada. El [diagnóstico](../discovery/PROJECT-ASSESSMENT.md) encontró una versión local de Node incompatible con Angular 22, Java fuera del `PATH` y el motor de Docker indisponible.

## Decisión

Usar un arranque nativo para Windows x64 con herramientas versionadas y verificadas en el directorio del proyecto. Empaquetar el frontend con el backend y servir ambos en HTTPS de loopback. Usar H2 en memoria y Flyway para cargar exclusivamente metadatos públicos sintéticos en una tabla de consulta dedicada. Exponer una sola consulta pública de lectura y denegar rutas por defecto.

## Consecuencias

El arranque requiere acceso a los orígenes oficiales en la primera compilación. El navegador debe confiar en el certificado local de esa ejecución. Los datos se generan de nuevo en cada inicio. Compose, H2 persistente y la consulta con sesión permanecen como trabajo posterior. El criterio SEC-002 sigue pendiente para UC-01.

## Seguimiento del arranque con Compose

La modalidad vigente conserva el origen HTTPS único y el catálogo en Oracle 19c aislado. La bitácora persiste en el mismo servicio, con cuentas separadas, y su disponibilidad se comprueba con los roles limitados de la aplicación antes de indicar que el arranque terminó. [Revisión y evidencia](../../evidence/docker/REVISION.md) · [ADR-009](ADR-009-oracle-runtime.md)
