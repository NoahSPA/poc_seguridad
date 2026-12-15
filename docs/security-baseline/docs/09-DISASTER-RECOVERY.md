# Recuperación ante desastres (DR)

D174–D178,D182. Objetivo de laboratorio: RPO ≤15 min, RTO ≤60 min, 100% de datos recuperables dentro del punto respaldado. No son resultados medidos ni SLA productivos. El conjunto de recuperación incluye Oracle, OpenBao, documentos externos si existen, aplicación, políticas, configuración y trazabilidad. Una copia de Oracle no basta si se pierden las claves.

## Custodia y respaldos

Configuración de referencia Shamir 3 de 5. Cinco custodios/ubicaciones protegidas independientes; no juntar shares, no incluirlos en repo, evidencia, variables de CI, conversación o snapshot. Verificar seal real; no reinicializar una instancia existente solo para cumplir referencia. Auto-unseal requiere recuperar también mecanismo de sellado externo; recovery keys no sustituyen ese mecanismo si se pierde. Material root no se usa de forma ordinaria. Separar custodios y operador de recuperación.

| Componente | Contenido mínimo |
|---|---|
| Oracle | Backup consistente, esquema/datos/versiones, políticas, índices, metadatos e inventario de claves requeridas; procedimiento de restauración probado. |
| OpenBao | Snapshot de storage persistente (Raft si ese es el backend real), configuración no secreta y material protegido requerido por seal. |
| Contenido externo | Backup cifrado de documentos/exportaciones retenidas y referencias consistentes. |
| App/infra | Commit, imágenes y versiones exactas, configuración reproducible, certificados/secretos por custodia independiente. |
| Seguridad y auditoría | Historial y journal/checkpoints externos suficientes para reconciliar cambios posteriores. |

Manifiesto: setId, ambiente, timestamp UTC y punto de consistencia por componente (SCN Oracle u otro comprobante), identidad exacta de claves/mount, versiones requeridas y disponibles, versión de formato, hashes y firma, ubicación protegida, política de retención, responsable y evidencia. No guardar paths con credenciales ni valores secretos. Coordinar escrituras/rotaciones durante captura o usar protocolo de consistencia verificado. Antes de activar nuevas versiones de clave garantizar recuperabilidad (no basta con backup antiguo). Cifrar y proteger backups fuera del dominio de fallo original, controlar acceso y probar restauración periódicamente.

## Procedimiento de laboratorio

1. Inventariar entorno y copias previas, comprobar capacidad, permisos y plan de reversión. Seleccionar datos sintéticos, punto respaldado y testigos esperados.
2. Capturar conjuntos compatibles; calcular hashes/firma y registrar metadatos sin secretos. Validar requerimientos de versiones por cada identidad de clave, no solo máximo numérico.
3. Crear entorno aislado independiente, redes y volúmenes separados, sin tráfico ordinario ni posibilidad de sobrescribir original. Recuperar configuración y Oracle/OpenBao/documentos según procedimiento de versión real. Nunca hacer restore destructivo sobre el original ni forzar incompatibilidad de snapshot como atajo. Custodios ejecutan desbloqueo; el agente no recibe shares.
4. Verificar identidad de claves, ciphertext histórico, AAD, índice HMAC, documentos, conteos e integridad del punto, prueba de búsquedas y operaciones autorizadas. Incompatibilidad o falta de material: bloquear servicio y registrar fallo.
5. Reconciliar políticas, roles, grupos, revocaciones y cambios posteriores mediante fuente independiente verificable. Si no es posible, mantener acceso restringido a afectados o todo el sistema según impacto. Invalidar sesiones/tokens, establecer nueva generación de revisión e invalidar cachés. No reactivar accesos revocados automáticamente.
6. Medir RTO desde incidente simulado hasta servicio seguro recuperado y aprobado; RPO como diferencia entre incidente/punto de datos confirmado y último punto consistente recuperable, con evidencia de escrituras testigo. Medir conjunto completo; no solo tiempo de arranque. Registrar pérdida de datos efectiva, controles y excepciones.
7. Obtener aprobación formal independiente antes de habilitar tráfico. Preservar originales y evidencias; limpiar ambiente de prueba solo con autorización y procedimiento seguro.

## Escenarios

DR-01 Oracle; DR-02 OpenBao; DR-03 pérdida simultánea; DR-04 backup incompatible; DR-05 umbral insuficiente; DR-06 historia; DR-07 revocación; DR-08 RTO/RPO; DR-09 restore aislado. Pruebas negativas no deben destruir las instancias originales. E2E-18/19. Comprobar custodia 3/5 sin exponer secretos. Si la infraestructura existente ya contiene evidencias, importarlas verificando commit, versiones, hashes y vigencia. No afirmar recuperación demostrada sin una restauración real.

Referencias oficiales consultadas 15-12-2026: [Storage](https://openbao.org/docs/concepts/storage/), [Raft API 2.6.x](https://openbao.org/docs/2.6.x/api/system/storage/raft/), [Seal/Unseal](https://openbao.org/docs/concepts/seal/). Ajustar comandos al backend y versión efectiva, no copiar procedimientos a ciegas.
