# Matriz de privilegios OpenBao

Las capacidades de la tabla proceden del HCL del repositorio. La capacidad efectiva depende de políticas agregadas, aliases de identidad y propiedades del token. Los permisos de renovación, emisión y auto-revocación se presentan como archivos separados. Su aplicación al clúster original requiere aprobación y una revisión de las políticas agregadas vigentes.

| Prueba | Identidad | Solicitudes permitidas | Denegaciones a verificar |
|---|---|---|---|
| ACL-01 | unijud-app | Lectura de 'transit/keys/unijud-reservados', datakey 256 bits y decrypt del mismo alias | Rotación, export, eliminación, actualización de configuración, snapshot, restore, creación de identidades y cualquier artefacto de otro alias |
| ACL-02 | unijud-rewrap | Update de 'transit/rewrap/unijud-reservados' | Datakey, decrypt, rotación, export, otros alias y rutas administrativas |
| ACL-03 | unijud-rotation | Lectura de metadatos y update de 'transit/keys/unijud-reservados/rotate' | Datakey, decrypt, exportación, eliminación, cambio de configuración y restauración |
| ACL-04 | unijud-backup | Read de 'sys/storage/raft/snapshot' | Restore estándar, restore forzado, acceso a Transit o identidades |
| ACL-05 | unijud-restore | Update de 'sys/storage/raft/snapshot' en clúster desechable y autorizado | Descarga de snapshot, restore forzado, acceso a Transit o identidades |
| ACL-06 | unijud-app-secret-id-issuer | Update de 'auth/approle/role/unijud-app/secret-id' con wrapping de 1 a 90 segundos | Emisión sin wrapping, TTL fuera de límites, lectura del rol o RoleID, otros AppRoles, mutaciones de políticas y Transit |
| ACL-07 | unijud-app más unijud-app-renewal | La renovación propia conserva el alcance de ACL-01 | Lookup/revoke propios, renovación de otro token, extensión sobre TTL máximo |
| ACL-08 | unijud-backup más unijud-backup-cleanup | Revocar el propio token service al terminar | Revocar otro token, restaurar o modificar políticas |

## Ejecución

1. En un clúster desechable y aislado con TLS y corpora sintéticos, cargar el HCL exacto y vincular un token por identidad. Excluir la política default y comparar permisos efectivos desde un administrador temporal. Guardar evidencia sanitizada.
2. Probar las solicitudes positivas con el token correspondiente. Ejecutar la rotación y restauración exclusivamente sobre los recursos desechables. En la instancia original se permiten consultas no destructivas autorizadas, incluido estado y capacidades, sin probar comandos de mutación sensibles.
3. En el entorno desechable comprobar negativas mediante estado HTTP. Para operaciones de alto impacto, comprobar previamente capacidades del token y usar un alias desechable o un destino nuevo, de modo que una configuración incorrecta carezca de impacto sobre la fuente. Guardar únicamente la categoría, el estado HTTP y marcas temporales.
4. Confirmar que un token de backup recién revocado es rechazado. Cuando la red o el servidor bloqueen la revocación, el emisor verifica el accessor y revoca o confirma expiración antes de cerrar la operación.

Un Raft aislado con TLS confirmó las capacidades efectivas representativas de ACL-01 a ACL-05 mediante `sys/capabilities-accessor`, usando las políticas del repositorio. El token con `backup` y `backup-cleanup` obtuvo un snapshot preliminar mediante el script en modo Docker y el CLI confirmó la auto-revocación. Quedan pendientes el rechazo comprobado de un segundo uso de esa credencial y la restauración efectiva de ACL-05. [Evidencia Raft y ACL](../../../evidence/crypto/openbao/raft-backup-contract.json) · [API Raft](https://openbao.org/docs/api/system/storage/raft/)

El ensayo de Agent verificó emisión envuelta y denegaciones de ACL-06, además de renovación efectiva, denegación de lookup y auto-revocación y rechazo al expirar el token de ACL-07. Verificó también la lectura y la denegación de rotación del alias de ACL-01. [Evidencia de identidad y pruebas sintéticas](../../../evidence/crypto/openbao/identity-and-snapshot-hardening.json)
