# Criptografía y OpenBao Transit

D159–D173,D179–D182. Cifrado de aplicación independiente de reserva; Oracle almacena datos protegidos, OpenBao administra claves y operaciones, PDP/PEP decide acceso. TDE/disco/backup complementarios, no sustitutos. No claves simétricas en Oracle ni token en Angular. Confirmar versión instalada, mount, almacenamiento, seal y capacidades API (en particular AAD, datakey, HMAC y rewrap); no usar documentación de versión futura como prueba de compatibilidad.

## Estrategia

Campos RIT, RUC, carátula, descripción, RUT, nombres, apellidos, razón social, domicilios/contactos y justificaciones sensibles: AES-256-GCM autenticado directo mediante Transit. Cifrado por campo o grupo de sensibilidad que no obligue a descifrar datos no autorizados. AAD canónica con dominio, ID de entidad, ID versión, código campo, versión formato; datos inmutables. En persona compartida, vincular AAD a persona/versión y evaluar acceso por participación. No usar atributos variables como estado o tribunal como AAD sin estrategia de migración. No reutilizar nonce bajo misma clave; no habilitar cifrado convergente por comodidad. No implementar primitivas propias.

Documentos: Envelope Encryption, una DEK por versión documental; obtener DEK protegida mediante OpenBao, usar plaintext solo temporalmente en memoria del componente autorizado. Cifrado autenticado por segmentos mediante biblioteca revisada para contenidos grandes. AAD/manifest autenticado vincula documento/versión, índices de segmentos, orden, longitud y fin; validar integridad antes de liberar cada segmento, detectar truncado/reordenamiento/duplicado. Diseñar manejo de archivos temporales y fallos sin plaintext persistente. Validar compatibilidad de biblioteca con AES-256-GCM aprobado; no diseñar formato AEAD propio. En Oracle/contenido privado almacenar ciphertext, DEK envuelta, KEK y formato/versiones. Exportaciones persistidas cifradas, TTL, ACL, revocación y auditoría de entrega; no URL pública. No prometer protección de datos ya entregados al cliente.

## Claves lógicas candidatas

| Clave | Propósito |
|---|---|
| unijud-causa-enc | Cifrado antecedentes de causa |
| unijud-persona-enc | Identidad civil |
| unijud-participacion-enc | Antecedentes procesales |
| unijud-documento-kek | Envoltura DEK documental |
| unijud-politica-enc | Justificaciones sensibles |
| unijud-idx-rit | HMAC RIT |
| unijud-idx-ruc | HMAC RUC |
| unijud-idx-rut | HMAC RUT |
| unijud-idx-nombre | HMAC nombre |
| unijud-auditoria-sign | Firma de checkpoints |
| unijud-exportacion-kek | Envoltura exportaciones |

Separar por propósito, dominio y ambiente; verificar claves ya existentes y evitar recrearlas. Referencia almacena identidad/mount/versión, no secreto. Inventariar formato de ciphertext y de índices. Metadatos mínimos necesarios para PDP (IDs, relaciones, tribunal, competencia, clasificación, estado) pueden permanecer operables y restringidos; documentar fuga residual de cardinalidad, igualdad y relaciones ante acceso privilegiado.

## Índices ciegos y búsqueda

HMAC-SHA256 con claves de indexación independientes; no SHA simple ni cifrado determinista para búsqueda. Normalización canónica y versionada: RUT sin puntos, dígito verificador unificado y formato validado; RIT compuesto por tribunal, competencia, tipo, rol, año (verificar unicidad de dominio real); RUC canónico validado; nombre normalizado Unicode, espacios y mayúsculas con reglas expresas de tildes y equivalencia. Codificación inequívoca de partes (no concatenación ambigua). Indexar exacto, no buscar fragmentos, LIKE, fuzzy o texto completo sin revisión. Versión de datos, clave HMAC y normalización en índice. Convertir formato HMAC del proveedor a RAW(32) sin perder versión.

La búsqueda por nombre procesal compara la versión registrada en la causa; histórica relaciona identidades/versiones con permiso independiente y autorización de relaciones. RUT solo devuelve causas autorizadas. Limitar frecuencia y abuso de consultas/HMAC, no exponer criterios o índices al cliente, auditar con IDs opacos. Igualdad y frecuencia son riesgos residuales, no prometer ocultamiento perfecto. Permitir sólo modalidades implementadas y autorizadas.

## Rotación y recuperación de claves

- Rotar crea nueva versión y no destruye las anteriores. Confirmar que nuevas escrituras usan versión activa, que versiones históricas siguen accesibles y que respaldos requieren versiones antiguas.
- Rewrap actualiza ciphertext o DEK envuelta sin devolver original al migrador; usar operación específica y preservar AAD/metadata. Si versión de proveedor no soporta operación requerida, documentar bloqueo y alternativa revisada (no bajar seguridad).
- Si DEK comprometida: recifrar con nueva DEK; rewrap no elimina exposición previa. Si KEK comprometida, evaluar incidente, rotar y recifrar según exposición; no asumir que rotación revierte filtración.
- HMAC: doble escritura o estrategia consistente durante transición, búsqueda por ambas versiones, backfill autorizado, verificación de completitud y retiro controlado. No perder coincidencias ni revelar duplicados. Job idempotente, checkpoints y control de concurrencia.
- Estados de gobierno: activa, en rotación, histórica, suspendida, comprometida, destruida. Traducir a configuración real de proveedor; no destruir versiones necesarias, no elevar mínimos de descifrado sin inventario de historia y backups. Prohibir borrado ordinario y claves exportables simétricas; backup protegido del storage, no exportación en claro.

## Identidades y controles

Identidades técnicas candidatas: app-encrypt, app-decrypt, app-index, crypto-rotation, crypto-reindex, crypto-admin, audit-signer, backup-operator. ACL por path/operación/clave, TTL y renovación acotadas; no root ordinario ni token compartido. El migrador de HMAC puede requerir lectura de datos solo para reindexación controlada; no conceder descifrado general a roles humanos. Verificar TLS y certificados, acceso privado, imágenes/versiones reproducibles, almacenamiento persistente, auditoría OpenBao y sanitización. Separar permisos para rewrap de decrypt. No publicar credenciales, shares, secretos, DEKs en claro, datos sensibles ni volcado de memoria. Revisar exposición en crash dumps y temporales. Un proceso con credenciales decrypt comprometido es riesgo residual.

## Verificación y referencias

CRI-01–15, DR-01–09. Probar sustitución ciphertext/AAD, alteración y truncado, rechazo por ACL, rotación y recuperación histórica, logs y fallos. Validar implementación contra versión exacta desplegada. Referencias oficiales consultadas el 15-12-2026: [Transit API](https://openbao.org/docs/next/api/secret/transit/), [Transit 2.5.x](https://openbao.org/docs/2.5.x/secrets/transit/), [NIST SP 800-57 Part 1 Rev. 5](https://csrc.nist.gov/pubs/sp/800/57/pt1/r5/final). Documentación `next` no constituye garantía de soporte en el laboratorio.
