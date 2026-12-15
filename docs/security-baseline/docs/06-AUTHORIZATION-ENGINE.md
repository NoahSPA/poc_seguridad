# Especificación del motor de autorización

D121–D138. PDP puro, PEP aplica, PIP resuelve hechos confiables, PAP administra políticas. Evaluación por acción, recurso y contexto, usando instante confiable y revisión efectiva. No confiar en JWT como fuente definitiva de permisos; comprobar sesión y estado actuales. No reutilizar decisiones PERMIT entre solicitudes.

## Semántica

- Sujetos: usuario activo, asignaciones vigentes de rol con ámbito, pertenencia vigente a grupos/tribunales. Para un permiso debe existir una asignación que lo habilite y cubra el mismo ámbito. No unir privilegio de A con ámbito de B. Verificar ámbito de destinatario de regla, especialmente rol colectivo.
- Alcance: global, competencia, tribunal, tipo causa, clasificación, conjunto, causa, recurso, campo. AND entre filtros de una fila; OR entre filas. Reglas particulares y políticas transversales publicadas se resuelven dinámicamente. Una regla de alcance global válida cubre futuras causas; no materializar copias. Atributos efectivos vienen de la fuente, no del request.
- Efecto: ALLOW explícito vigente requerido; cualquier DENY aplicable prevalece. Ausencia de ALLOW no es DENY persistido. Destinatario TODOS controlado. El permiso funcional faltante no puede suplirse con ALLOW. Regla heredable desciende si la acción es compatible; no hay herencia ascendente. Reserva total bloquea existencia y descendientes, incluso por acceso directo; no debe depender de configurar accidentalmente un DENY no heredable.
- Tiempo: inicio inclusivo, término exclusivo, revocación efectiva y condiciones tipadas declarativas. No ejecutar SQL/código arbitrario almacenado. Una condición desconocida que pueda cambiar el resultado implica INDETERMINATE. Evaluar con reloj confiable, no jobs de estados.
- Acciones y recurso: operaciones independientes. Visualizar un documento requiere autorización de contexto mínimo de causa y documento; autorización de causa no concede automáticamente todos los campos. Historia requiere permiso y política de versión. Para exportar, usar permisos de exportación propios, no exigir lectura como vía indirecta ni asumir exportación = lectura; evaluar campo/documento específico y reserva total.

## Contrato conceptual

```json
{"subjectId":"USR-DEMO","action":"DOCUMENTO_VISUALIZAR","resourceId":"DOC-DEMO","context":{"causaId":"CAU-DEMO","tribunalId":"TRIB-DEMO","competencia":"LABORAL"}}
```

Campos de contexto deben resolverse/verificarse en servidor. Respuesta interna: decisionId, decision (PERMIT/DENY/NOT_APPLICABLE/INDETERMINATE), reasonCode, policyVersions (plural si varias políticas), securityGeneration/revision, resourceId/version, action, evaluatedAt, nextExpiry, matchedAllowRules y matchedDenyRules, projection/obligations. No exponer detalles de reglas al cliente. Decisión interna ligada a operación, recurso, versión, identidad, revisión y tiempo; no credencial reutilizable del cliente.

```text
resolve trusted identity, action, resource and context at evaluation time
if identity invalid or no valid scoped functional permission: DENY
resolve applicable policies, descendants/ancestors, conditions and explicit rules
if evaluation uncertain and could affect access: INDETERMINATE
if total restriction or applicable DENY: DENY
if no applicable ALLOW: NOT_APPLICABLE
otherwise: PERMIT with scope, projections and obligations
PEP: only PERMIT is executable, subject to revalidation and audit
```

Para crear un recurso inexistente, evaluar autorización del ámbito de destino y operación de creación, no una regla sobre ID inexistente. Ingresador puede asociar personas/documentos iniciales en una transacción autorizada; retorno mínimo y opaco, sin lectura posterior implícita. Operaciones administrativas usan permiso, delegación y aprobación (bloque 2), no una autorización de lectura judicial.

## Consistencia y revocación

SECURITY_REVISION global monotónica, incrementada en la misma transacción que cambios efectivos de roles, permisos, pertenencias, usuarios/sesiones cuando afectan acceso, delegación, reglas, políticas y atributos de recursos. Fecha de expiración no requiere actualización de revisión. Lecturas coherentes de atributos y reglas (snapshot consistente o comprobación de revisión antes/después con retry acotado; validar estrategia Oracle real). Si cambió la revisión, descartar decisión y reevaluar desde una vista actualizada; no usar snapshot antiguo para revalidación final. Usar generación nueva tras DR.

Antes de entregar contenido, generar respuesta solo con campos autorizados, comprobar revisión y límites temporales nuevamente y persistir auditoría obligatoria. En escrituras protegidas, sincronizar validación/commit con modificación de seguridad (control de versión y coordinación transaccional). En descargas largas reevaluar en puntos acotados, antes de cada entrega según estrategia; detener resto si revocada. Documentar ventana residual entre chequeo y envío y probar carreras. No es posible recuperar bytes ya entregados ni afirmar atomicidad entre red y DB. Si coherencia no se puede garantizar, bloquear/reintentar de forma acotada. No cachear PERMIT entre solicitudes; solo catálogos inmutables/versionados.

## Buscador

1. Validar capacidad de listar/buscar y modalidad; validar criterio (RIT/RUC/RUT/nombre procesal/identidad histórica) y ámbito.
2. Generar índice ciego autorizado, consultar candidatos cifrados/metadatos dentro de alcance; verificar por candidato autorización de existencia, criterio y recurso. En búsqueda histórica, evaluar relación de versiones sin revelar relaciones no autorizadas.
3. Excluir causas/campos no autorizados antes de conteo, paginación, agrupación, filtro, autocompletado u ordenamiento. Si un campo no es apto para ordenar sin descifrar, no ofrecer esa función sin diseño aprobado. No descifrar masivamente para filtrar. No devolver totales previos al filtro. Si no puede garantizarse exactitud de paginación autorizada, bloquear/limitar modalidad, no falsear conteos.
4. Proyectar salida autorizada, descifrar selectivamente, revalidar y auditar. Acceso directo vuelve a evaluar. Respuesta de recurso inaccesible equivalente a inexistente cuando corresponda; permiso global ausente puede producir denegación genérica. Mitigar canales laterales de tiempo/volumen; documentar límites.

## Fallos y auditoría

Oracle/motor no disponibles, atributos incompletos, política inconsistente, auditoría obligatoria no persistible → no completar operación. OpenBao indisponible bloquea operaciones dependientes; no fallback plaintext ni bypass. Decisión y ejecución/entrega son eventos distintos. Desacoplar persistencia de denegaciones del rollback de negocio. No revelar motivos internos al solicitante.

## Verificación

AUT-01–15, BUS-01–12, MOT-01–18, E2E correspondientes. Pruebas deterministas con reloj inyectable, combinaciones de sujetos, orden de reglas, expiración, carreras controladas y dependencias reales para integración/E2E. El núcleo debe probarse sin Spring/Oracle, no únicamente mediante tests de controladores.
