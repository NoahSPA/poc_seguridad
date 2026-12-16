# Auditoría independiente de criptografía, Oracle y trazabilidad

Fecha: 2026-12-15. Lectura de implementación; no se modificó código del producto. Skills: unijud-cryptography y unijud-audit. Datos de hallazgos: `crypto-findings.json` (fuente de verdad de este informe).

## Evidencia actual y límites

Se compilaron las fuentes actuales de EnvelopeCrypto, ReservadoOperativo y KeyProvider con Java local 25, dependencia local spring-context, en crypto-probe/classes. La prueba usa KEK efímera sintética y no toca bases o servicios. Resultado real en crypto-probe/result.txt, versión y SHA-256 en crypto-probe/manifest.json. No representa E2E ni permisos efectivos Oracle.

La restauración histórica, privilegios append-only y 127 pruebas descritos en documentos preexistentes no se presentan como reejecutados. No se imprimieron ni leyeron secretos. El árbol tiene cambios ajenos en curso; los hallazgos aplican a la huella revisada.

## Fortalezas estáticas

- AES-256-GCM JCA y AES-KW estándar; DEK aleatoria por cifrado, nonce aleatorio 96 bits, tag 128 bits, doFinal antes de liberar datos. Probe confirma rechazo de bit flip y contexto distinto.
- TransitEnvelope vincula ID y versión con AAD canónico; no comparte la brecha del adaptador nuevo.
- OpenBaoTransit exige HTTPS y CA dedicada, verifica hostname, rechaza redirects, acota cuerpo/timeout/concurrencia y no propaga respuesta sensible en errores.
- Activación firmada v2 y pin Oracle buscan impedir escritura sin aprobación; continuidad conserva NO-GO en vez de declarar recuperación completa.
- AuditStorage configura COMMIT_WRITE IMMEDIATE,WAIT para Oracle; AuditProvisioning separa INSERT y SELECT, sin UPDATE/DELETE de aplicación sobre eventos. Esto requiere verificar grants efectivos en entorno.

## Hallazgos

### SEC-2001 — El modelo nuevo entrega contenido y cambia privilegios sin auditoría durable

- **estado**: ABIERTO
- **evidencia_cierre**: None
- **cvss**: None
- **referencia_tecnica**: SECURITY.md; docs/BASES-CONCURSO.md; criptografía autenticada y mediación completa
- **nivel_confianza**: ALTO
- **probabilidad**: MEDIA
- **medida_compensatoria**: Mantener el nuevo vertical fuera de una demostración de cumplimiento hasta corregir y revalidar.
- **riesgo_residual**: La PoC no acredita operación productiva ni resistencia ante control total del servidor.
- **prueba_requerida**: Regresión negativa y positiva sobre Oracle aislado, incluyendo fallo de dependencias.
- **esfuerzo_estimado**: MEDIO
- **prioridad**: P0
- **categoria**: Deficiencia de un control
- **componente**: features/modelo; auditoría
- **archivo_linea**: backend/src/main/java/cl/unijud/poc/features/modelo/ModeloController.java:94; backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:259; backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:346; backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:348
- **requisito_relacionado**: UC-03; UC-04; UC-06; UC-07; Pilar G
- **descripcion**: El GET de contenido llama directamente a descargar; el servicio descifra y retorna 200 sin invocar bitácora. Las mutaciones de grants/roles/permisos tampoco registran evento. No hay dependencia de auditoría en las cuatro clases del modelo ni trigger de inserción de eventos en el DDL revisado.
- **evidencia_objetiva**: Lectura estática actual del controlador, servicio, repositorio y DDL. El DDL append-only protege eventos existentes pero no los genera para estas operaciones. No se ejecutó fallo real de bitácora en HTTP.
- **condiciones_observadas**: Árbol de trabajo incluye features/modelo sin seguimiento Git y rutas activas en SecurityConfiguration.
- **impacto_tecnico**: Entrega sin garantía de evento durable; cambios privilegiados sin atribución forense; fallo de bitácora no controla este flujo.
- **impacto_institucional**: Imposibilidad de demostrar quién leyó o concedió acceso a información judicial.
- **severidad**: ALTO
- **cwe**: CWE-778
- **causa_raiz**: Nuevo corte vertical no integra las obligaciones de auditoría del flujo existente.
- **medida_correctiva**: Aplicar obligación durable previa a entrega y atomicidad de cambios de permisos con eventos; registrar denegaciones y correlación en el modelo nuevo.
- **criterio_aceptacion**: Bitácora indisponible impide entrega; mutación y evento se confirman o revierten juntos; pesquisa permite correlacionarlos.

### SEC-2002 — Sobres del modelo no autentican documento ni versión

- **estado**: ABIERTO
- **evidencia_cierre**: None
- **cvss**: None
- **referencia_tecnica**: SECURITY.md; docs/BASES-CONCURSO.md; criptografía autenticada y mediación completa
- **nivel_confianza**: ALTO
- **probabilidad**: MEDIA
- **medida_compensatoria**: Mantener el nuevo vertical fuera de una demostración de cumplimiento hasta corregir y revalidar.
- **riesgo_residual**: La PoC no acredita operación productiva ni resistencia ante control total del servidor.
- **prueba_requerida**: Repetir probe y prueba Oracle intercambiando sobres sintéticos entre objetos/revisiones; ambos deben rechazarse.
- **esfuerzo_estimado**: MEDIO
- **prioridad**: P1
- **categoria**: Vulnerabilidad confirmada en componente
- **componente**: ReservadoOperativo / ModeloServicio
- **archivo_linea**: backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java:27; backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java:46; backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:221; backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:274; backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:682
- **requisito_relacionado**: UC-03; Pilar C; Pilar E
- **descripcion**: El AAD del contenido solo distingue contenido:RIT y versión fija 1. Dos documentos o versiones de la misma causa tienen idéntico contexto autenticado. RIT usa el contexto global rit. Sustituir el sobre completo entre esas posiciones no falla por autenticación GCM.
- **evidencia_objetiva**: crypto-probe/result.txt: compilación de fuentes actuales y prueba JCA aislada acepta contexto igual, rechaza otra causa y bit flip. No se ha demostrado explotación HTTP ni modificación Oracle.
- **condiciones_observadas**: Atacante con capacidad de intercambiar blob y nonce o fallo de asociación en persistencia. No requiere conocer KEK para intercambiar un sobre completo.
- **impacto_tecnico**: Sustitución/replay de contenido válido bajo identidad documental distinta; GCM protege bytes pero no su atribución al documento o revisión.
- **impacto_institucional**: Integridad de la pieza judicial y su historial no quedan autenticados.
- **severidad**: ALTO
- **cwe**: CWE-345
- **causa_raiz**: API de cifrado de campos omite identidad inmutable y revisión, pese a que TransitEnvelope sí las incorpora.
- **medida_correctiva**: AAD canónico con dominio, ID causa/documento, campo y versión; persistir versión de formato y migración explícita del legado.
- **criterio_aceptacion**: Intercambio de sobres entre documentos y replay entre versiones fallan; lectura propia y rewrap mantienen integridad.

### SEC-2003 — El modelo cifrado nuevo evita la activación y custodia Transit

- **estado**: ABIERTO
- **evidencia_cierre**: None
- **cvss**: None
- **referencia_tecnica**: SECURITY.md; docs/BASES-CONCURSO.md; criptografía autenticada y mediación completa
- **nivel_confianza**: ALTO
- **probabilidad**: MEDIA
- **medida_compensatoria**: Mantener el nuevo vertical fuera de una demostración de cumplimiento hasta corregir y revalidar.
- **riesgo_residual**: La PoC no acredita operación productiva ni resistencia ante control total del servidor.
- **prueba_requerida**: Regresión negativa y positiva sobre Oracle aislado, incluyendo fallo de dependencias.
- **esfuerzo_estimado**: MEDIO
- **prioridad**: P0
- **categoria**: Debilidad arquitectónica
- **componente**: ReservadoOperativo / EnvironmentKeyProvider / TransitConfiguration
- **archivo_linea**: backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java:8; backend/src/main/java/cl/unijud/poc/shareds/cryptography/ReservadoOperativo.java:27; backend/src/main/java/cl/unijud/poc/shareds/cryptography/EnvironmentKeyProvider.java:17; backend/src/main/java/cl/unijud/poc/shareds/cryptography/transit/TransitConfiguration.java:13; docs/security/crypto/CONTRATO-ACTIVACION.md:3
- **requisito_relacionado**: UC-03; Pilar E; Decisión de activación Transit v2 (adicional a las bases)
- **descripcion**: Nuevo modelo inyecta EnvelopeCrypto con KEK de entorno sin SignedActivation, pin Oracle ni TransitDocumentStore. Los registros se describen como referencias OPENBAO en catálogo pero el material se obtiene de POC_KEK_Vn. La base permite KEK por entorno; el hallazgo es la divergencia respecto de la garantía de activación y recuperabilidad declarada, no el uso de entorno por sí solo.
- **evidencia_objetiva**: Rutas estáticas de inyección y llamadas; contrato exige activación pendiente. No se ejerció escritura real con pin CLOSED.
- **condiciones_observadas**: POC_KEK configurada y privilegios de crear/modificar modelo; Transit puede estar deshabilitado o CLOSED.
- **impacto_tecnico**: NO-GO de Transit no constituye bloqueo global de escritura cifrada; dos dominios de claves y formatos conviven sin migración demostrada.
- **impacto_institucional**: Presentación podría atribuir custodia y recuperación Transit a datos que no usan ese proveedor.
- **severidad**: ALTO
- **cwe**: None
- **causa_raiz**: Integración nueva reutiliza cifrado legado y no la frontera de activación aprobada.
- **medida_correctiva**: Definir explícitamente alcance legado y operativo; integrar proveedor/aprobación aprobados o mantener vertical nuevo inhabilitado hasta decisión documentada.
- **criterio_aceptacion**: Con activación CLOSED la escritura operativa se rechaza; cada ciphertext identifica proveedor/clave real y dispone de recuperación demostrada.

### SEC-2004 — Recuperación integral Transit y copias independientes no acreditadas

- **estado**: BLOQUEADO
- **evidencia_cierre**: None
- **cvss**: None
- **referencia_tecnica**: SECURITY.md; docs/BASES-CONCURSO.md; criptografía autenticada y mediación completa
- **nivel_confianza**: ALTO
- **probabilidad**: MEDIA
- **medida_compensatoria**: Conservar NO-GO; mantener datos exclusivamente sintéticos y custodiar copias existentes.
- **riesgo_residual**: La PoC no acredita operación productiva ni resistencia ante control total del servidor.
- **prueba_requerida**: Regresión negativa y positiva sobre Oracle aislado, incluyendo fallo de dependencias.
- **esfuerzo_estimado**: MEDIO
- **prioridad**: P1
- **categoria**: Insuficiencia de evidencia
- **componente**: Continuidad Oracle/OpenBao
- **archivo_linea**: docs/security/crypto/CONCILIACION-OPERACIONAL-2026-12-15.md:3; docs/security/crypto/CONCILIACION-OPERACIONAL-2026-12-15.md:7; evidence/crypto/evidence-index.json:2
- **requisito_relacionado**: Manejo total / operación reproducible; UC-03; Objetivo adicional de continuidad institucional
- **descripcion**: Conciliación reconoce restauración Raft/KEK y RMAN del proveedor anterior, sin corpus Transit; copias en C: sin independencia física acreditada. NO APTO y CR-DR01 PARTIAL son coherentes con evidencia disponible.
- **evidencia_objetiva**: Documentos y estado estructurado históricos revisados, no se repitió restauración ni se inspeccionaron respaldos secretos.
- **condiciones_observadas**: Restauración conjunta, corpus y reconciliación de permisos pendientes; no se infiere pérdida efectiva de datos.
- **impacto_tecnico**: No se demuestra recuperación autorizada de todas las versiones de contenido tras pérdida del servicio/almacenamiento.
- **impacto_institucional**: Continuidad y conservación de información judicial no tienen garantía demostrada.
- **severidad**: ALTO
- **cwe**: None
- **causa_raiz**: Ensayo operativo parcial y dependencia de custodia/infraestructura independiente pendientes.
- **medida_correctiva**: Ensayar restauración Oracle + Raft + claves + corpus en destinos nuevos; medir RPO/RTO y reconciliar revocaciones y secuencias.
- **criterio_aceptacion**: 100% del corpus y versiones recuperables, hashes verificados, autorización posterior correcta y dos dominios independientes acreditados.

### SEC-2005 — Nueva versión documental conserva versión KEK anterior tras rotación

- **estado**: ABIERTO
- **evidencia_cierre**: None
- **cvss**: None
- **referencia_tecnica**: SECURITY.md; docs/BASES-CONCURSO.md; criptografía autenticada y mediación completa
- **nivel_confianza**: ALTO
- **probabilidad**: MEDIA
- **medida_compensatoria**: Mantener el nuevo vertical fuera de una demostración de cumplimiento hasta corregir y revalidar.
- **riesgo_residual**: La PoC no acredita operación productiva ni resistencia ante control total del servidor.
- **prueba_requerida**: Regresión negativa y positiva sobre Oracle aislado, incluyendo fallo de dependencias.
- **esfuerzo_estimado**: MEDIO
- **prioridad**: P1
- **categoria**: Deficiencia de un control
- **componente**: ModeloServicio / ModeloRepositorio
- **archivo_linea**: backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java:310; backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:272; backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:285; backend/src/main/java/cl/unijud/poc/features/modelo/ModeloRepositorio.java:315
- **requisito_relacionado**: UC-03; Pilar E; Manejo total / gestión de claves
- **descripcion**: modificarDocumento cifra con clave activa y transmite su versión como texto dek; nuevaVersionDocumento guarda version_kek usando actual.versionClave(). La lectura utiliza version_kek, no el texto dek. Si la clave activa cambia V1→V2, el ciphertext V2 queda etiquetado V1. Nombre conserva además sobre anterior, por lo que una sola versión no representa ambos campos al rotar.
- **evidencia_objetiva**: Flujo de argumentos y SQL actuales revisado. No ejecutado E2E Oracle con dos KEK.
- **condiciones_observadas**: Documento existente V1, cambio de clave activa a V2 y modificación de contenido.
- **impacto_tecnico**: Descifrado posterior falla cerrado por clave errónea; disponibilidad y recuperación dependen de reparar metadatos. No prueba pérdida irreversible si V2 se conserva.
- **impacto_institucional**: Documento actualizado puede quedar ilegible en operación autorizada.
- **severidad**: ALTO
- **cwe**: CWE-682
- **causa_raiz**: Metadato de versión se copia del registro anterior en vez del sobre recién generado; esquema agrupa campos con versiones distintas.
- **medida_correctiva**: Persistir metadatos exactos por sobre/campo o recifrar coherentemente ambos; diseñar y probar migración/rotación.
- **criterio_aceptacion**: Crear V1, activar V2, modificar y leer versiones histórica/actual; KEK seleccionada coincide para cada campo; fallo inyectado revierte mutación.

## Evaluación propuesta por dimensión

| Dimensión | Observada | Objetivo | Evidencia/confianza |
|---|---:|---:|---|
| Criptografía | 2 | 4 | Primitivas implementadas y probe actual; integración nueva rompe AAD. Alta. |
| Claves y secretos | 2 | 4 | Dos proveedores y activación no unificada. Alta estática. |
| Datos Oracle | 2 | 4 | DDL disponible, no se revalidaron grants efectivos ni recuperación. Media. |
| Auditoría | 2 | 4 | Implementación histórica durable, cobertura nueva ausente. Alta estática. |
| Recuperación | 1 | 4 | Corpus Transit sin restauración demostrada; evidencia histórica parcial. Alta sobre brecha, limitada sobre operación. |

No se promedia para ocultar dimensiones deficientes. Gates de cifrado, auditoría y recuperación no aprobables para todo el árbol actual. Prioridad P0: cobertura de auditoría e integración de bloqueo operativo; P1: AAD, metadatos de rotación y recuperación reproducible. Una firma, ciphertext o tabla append-only no acredita por sí sola recuperabilidad o cobertura de eventos.
