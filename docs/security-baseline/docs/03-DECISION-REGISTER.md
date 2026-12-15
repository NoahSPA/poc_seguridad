# Registro maestro de decisiones — D01–D202

Versión 1.0 conceptual · 15-12-2026. Se preserva la numeración original (incluye propuestas históricas y ratificaciones). Los seis bloques finales se aprobaron explícitamente. Una propuesta temprana no se convierte automáticamente en decisión aprobada; se marca ratificada cuando su principio quedó cubierto por una aprobación posterior. Los detalles técnicos no incluidos en esa aprobación siguen siendo candidatos. Si existe contradicción, prevalece la decisión posterior explícita; especialmente D14 frente a D61–D63. No equivale a implementación ni prueba.

| ID | Decisión | Estado | Referencia / nota | Origen |
|---|---|---|---|---|
| D01 | Usuarios asociados a roles | APROBADA | D103 | Conversación inicial |
| D02 | Operaciones restringidas por roles | APROBADA | D101,D123 | Conversación inicial |
| D03 | Causas restringidas por defecto | APROBADA | D61,D123 | Conversación inicial |
| D04 | Información judicial cifrada | APROBADA | D159 | Conversación inicial |
| D05 | Acceso condicionado a política de reserva | APROBADA | D123 | Conversación inicial |
| D06 | Personas asociadas a causas | APROBADA | D144 | Conversación inicial |
| D07 | Permisos funcionales granulares asociados a roles | APROBADA | D101 | Conversación inicial |
| D08 | Denegación por defecto | APROBADA | D123 | Conversación inicial |
| D09 | Separación de administración TI y acceso judicial | RATIFICADA_POR_BLOQUE | D105,D110 | Conversación inicial |
| D10 | Búsqueda mediante índices ciegos | RATIFICADA_POR_BLOQUE | D167 | Conversación inicial |
| D11 | Auditoría de accesos y denegaciones | RATIFICADA_POR_BLOQUE | D185 | Conversación inicial |
| D12 | Alcance y jerarquía de autorizaciones y reservas | RATIFICADA_POR_BLOQUE | D22,D26,D125,D148 | Conversación inicial |
| D13 | Catálogo definitivo de roles | RATIFICADA_POR_BLOQUE | D100,D101 | Conversación inicial |
| D14 | Creación sin derechos implícitos; las políticas explícitas preexistentes sí pueden habilitar acceso | ACTUALIZADA | D61-D63,D128 | Conversación inicial |
| D15 | Autorizaciones diferenciadas por operación | RATIFICADA_POR_BLOQUE | D67-D70,D147 | Conversación inicial |
| D16 | Vigencia temporal y revocación | APROBADA | D42-D47 | Conversación inicial |
| D17 | Otorgamiento y revocación mediante permisos asociados a roles | APROBADA | D111 | Conversación inicial |
| D18 | Administrador de tribunal como posible rol otorgante | APROBADA | D100,D101 | Conversación inicial |
| D19 | Roles con ámbitos organizacionales | RATIFICADA_POR_BLOQUE | D104,D115 | Conversación inicial |
| D20 | Gestión de acceso separada de lectura de contenido | RATIFICADA_POR_BLOQUE | D105,D110,D111 | Conversación inicial |
| D21 | Prevención de escalada de privilegios | RATIFICADA_POR_BLOQUE | D112-D114 | Conversación inicial |
| D22 | Destinatarios usuario, rol, tribunal y grupo | APROBADA | D149 | Conversación inicial |
| D23 | Evaluación dinámica de pertenencias vigentes | RATIFICADA_POR_BLOQUE | D129,D132 | Conversación inicial |
| D24 | Motor centralizado de políticas | RATIFICADA_POR_BLOQUE | D121 | Conversación inicial |
| D25 | DENY aplicable prevalece sobre cualquier ALLOW | APROBADA | D123,D147 | Conversación inicial |
| D26 | Reserva total y parcial | APROBADA | D126,D146 | Conversación inicial |
| D27 | Restricción de documentos específicos | APROBADA | D146 | Conversación inicial |
| D28 | Restricción de personas asociadas | APROBADA | D146 | Conversación inicial |
| D29 | Restricción de campos sensibles | APROBADA | D137,D146 | Conversación inicial |
| D30 | Recursos protegidos jerárquicos | RATIFICADA_POR_BLOQUE | D146 | Conversación inicial |
| D31 | Generalización a reglas de acceso | RATIFICADA_POR_BLOQUE | D147 | Conversación inicial |
| D32 | Herencia de reglas entre recursos | RATIFICADA_POR_BLOQUE | D125 | Conversación inicial |
| D33 | Cifrado compatible con granularidad de autorización | RATIFICADA_POR_BLOQUE | D137,D161-D165 | Conversación inicial |
| D34 | Filtrado exclusivamente en backend | RATIFICADA_POR_BLOQUE | D137 | Conversación inicial |
| D35 | Separar políticas y descifrado | RATIFICADA_POR_BLOQUE | D134 | Conversación inicial |
| D36 | Ninguna prioridad de destinatarios invalida DENY | APROBADA | D25 | Conversación inicial |
| D37 | Herencia descendente configurable | RATIFICADA_POR_BLOQUE | D125 | Conversación inicial |
| D38 | Diferenciar revocar ALLOW de levantar DENY | RATIFICADA_POR_BLOQUE | D101,D147 | Conversación inicial |
| D39 | Fail Closed ante fallos del motor | RATIFICADA_POR_BLOQUE | D135 | Conversación inicial |
| D40 | Simulación administrativa de políticas | RATIFICADA_POR_BLOQUE | D101,D116 | Conversación inicial |
| D41 | Pruebas automatizadas de conflictos | RATIFICADA_POR_BLOQUE | D138,D189 | Conversación inicial |
| D42 | Reglas permanentes | APROBADA | D147 | Conversación inicial |
| D43 | Reglas temporales | APROBADA | D147 | Conversación inicial |
| D44 | Reglas programadas | APROBADA | D147 | Conversación inicial |
| D45 | Reglas condicionadas | APROBADA | D147 | Conversación inicial |
| D46 | Reglas por estado procesal | APROBADA | D147 | Conversación inicial |
| D47 | Historial de modificaciones | APROBADA | D154 | Conversación inicial |
| D48 | Políticas publicadas inmutables y versionadas | RATIFICADA_POR_BLOQUE | D116,D154 | Conversación inicial |
| D49 | Evaluación temporal en cada solicitud | RATIFICADA_POR_BLOQUE | D129,D132 | Conversación inicial |
| D50 | Reconstrucción histórica de decisiones | RATIFICADA_POR_BLOQUE | D155,D183 | Conversación inicial |
| D51 | Políticas globales | APROBADA | D147 | Conversación inicial |
| D52 | Políticas por competencia y tribunal | APROBADA | D148 | Conversación inicial |
| D53 | Políticas por tipo de causa | APROBADA | D148 | Conversación inicial |
| D54 | Políticas por clasificación de sensibilidad | APROBADA | D148 | Conversación inicial |
| D55 | Aplicación a causas y recursos futuros dentro del alcance | APROBADA | D63,D147 | Conversación inicial |
| D56 | Combinación de criterios de alcance | RATIFICADA_POR_BLOQUE | D148 | Conversación inicial |
| D57 | Catálogo de clasificación de seguridad | RATIFICADA_POR_BLOQUE | D146,D148; valores concretos técnicos propuestos | Conversación inicial |
| D58 | Simulación de impacto antes de publicar | RATIFICADA_POR_BLOQUE | D116 | Conversación inicial |
| D59 | Ciclo controlado de publicación | RATIFICADA_POR_BLOQUE | D116 | Conversación inicial |
| D60 | Administración de políticas limitada por ámbito | RATIFICADA_POR_BLOQUE | D115 | Conversación inicial |
| D61 | Todas las causas restringidas aunque exista acceso autorizado | APROBADA | D159 | Conversación inicial |
| D62 | Autorizaciones explícitas globales | APROBADA | D147 | Conversación inicial |
| D63 | Autorizaciones globales incluyen causas futuras | APROBADA | D147 | Conversación inicial |
| D64 | Mismo rol con distintos alcances de usuarios | RATIFICADA_POR_BLOQUE | D104 | Conversación inicial |
| D65 | Operaciones y alcances independientes | RATIFICADA_POR_BLOQUE | D104,D127 | Conversación inicial |
| D66 | Resolución dinámica de autorizaciones transversales | RATIFICADA_POR_BLOQUE | D129 | Conversación inicial |
| D67 | Listar, buscar y visualizar son independientes | APROBADA | D101 | Conversación inicial |
| D68 | Descargar y exportar son independientes | APROBADA | D101,D120 | Conversación inicial |
| D69 | Control de campos utilizados como criterios de búsqueda | APROBADA | D133 | Conversación inicial |
| D70 | Búsqueda y visualización de campo independientes | APROBADA | D133,D137 | Conversación inicial |
| D71 | Permiso específico CAUSA_EXISTENCIA_CONSULTAR | PROPUESTA_PENDIENTE | No figura en matriz aprobada; D126 exige impedir descubrimiento; no agregar permiso sin aprobación | Conversación inicial |
| D72 | Paginación y conteos solo de resultados autorizados | RATIFICADA_POR_BLOQUE | D133 | Conversación inicial |
| D73 | Búsqueda mediante índices ciegos | RATIFICADA_POR_BLOQUE | D167 | Conversación inicial |
| D74 | Separación de claves de cifrado e indexación | RATIFICADA_POR_BLOQUE | D164,D167 | Conversación inicial |
| D75 | Catálogo funcional por dominio | RATIFICADA_POR_BLOQUE | D101 | Conversación inicial |
| D76 | Personas de la causa no son usuarios | APROBADA | D143,D144 | Conversación inicial |
| D77 | Separar identidad civil e identidad de acceso | APROBADA | D143 | Conversación inicial |
| D78 | Sin vínculo directo usuario-persona en PoC | APROBADA | D143 | Conversación inicial |
| D79 | Calidades procesales distintas de roles de seguridad | APROBADA | D143,D144 | Conversación inicial |
| D80 | Datos personales cifrados y reservados | APROBADA | D159 | Conversación inicial |
| D81 | Identidad civil centralizada | RATIFICADA_POR_BLOQUE | D143 | Conversación inicial |
| D82 | Antecedentes particulares e históricos por causa | RATIFICADA_POR_BLOQUE | D144 | Conversación inicial |
| D83 | Prohibir consultas de personas que eludan reserva | RATIFICADA_POR_BLOQUE | D126,D133,D137 | Conversación inicial |
| D84 | Cambios de identidad no modifican causas anteriores | APROBADA | D91,D143,D144 | Conversación inicial |
| D85 | Versionamiento de identidad civil | RATIFICADA_POR_BLOQUE | D143 | Conversación inicial |
| D86 | Identificador permanente independiente de RUT | RATIFICADA_POR_BLOQUE | D140 | Conversación inicial |
| D87 | Participación referencia versión concreta de identidad | RATIFICADA_POR_BLOQUE | D143,D144 | Conversación inicial |
| D88 | Inmutabilidad de antecedentes versionados | RATIFICADA_POR_BLOQUE | D154 | Conversación inicial |
| D89 | Rectificación procesal conserva historial | APROBADA | D144 | Conversación inicial |
| D90 | Autorización independiente de historial de identidad | RATIFICADA_POR_BLOQUE | D101,D133,D137 | Conversación inicial |
| D91 | Sin propagación automática de cambios civiles | APROBADA | D144 | Conversación inicial |
| D92 | Rectificación expresa mediante permisos | APROBADA | D101,D144 | Conversación inicial |
| D93 | Conservar antecedentes anteriores | APROBADA | D154 | Conversación inicial |
| D94 | Versionamiento civil y procesal independiente | RATIFICADA_POR_BLOQUE | D143,D144 | Conversación inicial |
| D95 | Justificación obligatoria de rectificación | PROPUESTA_PENDIENTE | Propuesta coherente con auditoría; confirmar detalle antes de imponer cambios no aprobados | Conversación inicial |
| D96 | Versionamiento transaccional | RATIFICADA_POR_BLOQUE | D141,D144 | Conversación inicial |
| D97 | Búsqueda por RUT con permiso independiente | APROBADA | D101 | Conversación inicial |
| D98 | Búsqueda por nombre registrado en causa | APROBADA | D101 | Conversación inicial |
| D99 | Búsqueda transversal por identidad histórica con permiso independiente | APROBADA | D101 | Conversación inicial |
| D100 | Catálogo inicial de ocho roles | APROBADA |  | Bloque 1 |
| D101 | Matriz inicial de 39 permisos funcionales conforme a selección del usuario | APROBADA |  | Bloque 1 |
| D102 | Roles configurables desde el modelo de datos | APROBADA |  | Bloque 1 |
| D103 | Múltiples roles por usuario | APROBADA |  | Bloque 1 |
| D104 | Asignaciones de roles con ámbito y vigencia | APROBADA |  | Bloque 1 |
| D105 | Separación de administración tecnológica y judicial | APROBADA |  | Bloque 1 |
| D106 | Rol especializado de administración de seguridad | APROBADA |  | Bloque 1 |
| D107 | Ningún rol puede omitir el motor de políticas | APROBADA |  | Bloque 1 |
| D108 | Auditoría de cambios de roles y permisos | APROBADA |  | Bloque 1 |
| D109 | Prohibición de combinar atribuciones entre ámbitos incompatibles | APROBADA |  | Bloque 1 |
| D110 | Separación de autoridades: administración tecnológica, seguridad, tribunal y acceso judicial | APROBADA |  | Bloque 2 |
| D111 | Autoridad de delegación independiente de lectura y limitada a permisos y recursos delegables | APROBADA |  | Bloque 2 |
| D112 | Prevención de escalada directa: controlar autoasignaciones de roles, permisos y autorizaciones | APROBADA |  | Bloque 2 |
| D113 | Prevención de escalada indirecta mediante grupos, tribunales o políticas | APROBADA |  | Bloque 2 |
| D114 | Doble control Maker-Checker para operaciones críticas definidas | APROBADA |  | Bloque 2 |
| D115 | Administración por ámbitos global, competencia y tribunal | APROBADA |  | Bloque 2 |
| D116 | Publicación controlada: versionamiento, validación, aprobación y publicación de políticas | APROBADA |  | Bloque 2 |
| D117 | Acceso excepcional temporal y controlado sin omitir reservas | APROBADA |  | Bloque 2 |
| D118 | Revalidar permisos y políticas al ejecutar solicitudes aprobadas | APROBADA |  | Bloque 2 |
| D119 | Auditar solicitudes, aprobaciones, rechazos y ejecución | APROBADA |  | Bloque 2 |
| D120 | Exportación requiere autorización explícita sobre los recursos aunque exista permiso funcional | APROBADA |  | Bloque 2 |
| D121 | Motor centralizado con componentes PDP, PEP, PIP y PAP diferenciados | APROBADA |  | Bloque 3 |
| D122 | Núcleo independiente de Spring, Oracle y OpenBao | APROBADA |  | Bloque 3 |
| D123 | Algoritmo único y determinista de evaluación | APROBADA |  | Bloque 3 |
| D124 | Estados PERMIT, DENY, NOT_APPLICABLE e INDETERMINATE | APROBADA |  | Bloque 3 |
| D125 | Herencia descendente configurable sin autorización ascendente implícita | APROBADA |  | Bloque 3 |
| D126 | Reserva total impide descubrir causa y acceder directamente a descendientes | APROBADA |  | Bloque 3 |
| D127 | Aislamiento de ámbitos entre asignaciones de roles | APROBADA |  | Bloque 3 |
| D128 | Creación independiente de lectura | APROBADA |  | Bloque 3 |
| D129 | Autorización vigente por solicitud, no depender del token | APROBADA |  | Bloque 3 |
| D130 | No reutilizar decisiones positivas entre solicitudes en la PoC | APROBADA |  | Bloque 3 |
| D131 | SECURITY_REVISION y revalidación para cambios concurrentes | APROBADA |  | Bloque 3 |
| D132 | Revocación efectiva para nuevas solicitudes y en curso, incluidos límites temporales | APROBADA |  | Bloque 3 |
| D133 | Búsqueda protegida: criterios, resultados, conteos, filtros y paginación | APROBADA |  | Bloque 3 |
| D134 | Descifrado vinculado de forma verificable a decisión válida | APROBADA |  | Bloque 3 |
| D135 | Fail Closed cuando no pueda garantizarse seguridad | APROBADA |  | Bloque 3 |
| D136 | No completar operaciones protegidas sin persistir evidencia obligatoria | APROBADA |  | Bloque 3 |
| D137 | Proyección segura exclusivamente de recursos y campos autorizados | APROBADA |  | Bloque 3 |
| D138 | Pruebas automatizadas de autorización, concurrencia y fallos | APROBADA |  | Bloque 3 |
| D139 | Modelo relacional consolidado en siete dominios sin duplicidades | APROBADA |  | Bloque 4 |
| D140 | Identificadores opacos independientes de RUT, RIT y RUC | APROBADA |  | Bloque 4 |
| D141 | PK, FK, UNIQUE, CHECK y controles transaccionales | APROBADA |  | Bloque 4 |
| D142 | Versionamiento de causas y cambios organizacionales históricos | APROBADA |  | Bloque 4 |
| D143 | Identidad civil permanente y versiones de antecedentes | APROBADA |  | Bloque 4 |
| D144 | Versionamiento procesal y rectificaciones | APROBADA |  | Bloque 4 |
| D145 | Versionamiento documental | APROBADA |  | Bloque 4 |
| D146 | Recursos jerárquicos con integridad referencial y sin ciclos | APROBADA |  | Bloque 4 |
| D147 | Modelo unificado ALLOW, DENY, condiciones y alcances | APROBADA |  | Bloque 4 |
| D148 | AND dentro del alcance y OR entre alcances | APROBADA |  | Bloque 4 |
| D149 | Destinatarios usuario, rol, tribunal, grupo y todos con integridad | APROBADA |  | Bloque 4 |
| D150 | Delegación, solicitudes, aprobaciones y ejecución persistentes | APROBADA |  | Bloque 4 |
| D151 | Referencias de claves, nunca material secreto | APROBADA |  | Bloque 4 |
| D152 | Índices ciegos vinculados a versiones de datos, claves y normalización | APROBADA |  | Bloque 4 |
| D153 | SECURITY_REVISION global transaccional para PoC | APROBADA |  | Bloque 4 |
| D154 | Impedir sobrescritura o eliminación ordinaria de antecedentes históricos | APROBADA |  | Bloque 4 |
| D155 | Auditoría persistente de decisiones, operaciones e integridad | APROBADA |  | Bloque 4 |
| D156 | Mínimo privilegio Oracle: separar cuentas de aplicación, migración, administración y auditoría | APROBADA |  | Bloque 4 |
| D157 | Migraciones no destructivas que reutilicen lo existente | APROBADA |  | Bloque 4 |
| D158 | Pruebas automatizadas de integridad, versionamiento y concurrencia | APROBADA |  | Bloque 4 |
| D159 | Cifrado a nivel de aplicación independiente de reservas | APROBADA |  | Bloque 5 |
| D160 | OpenBao Transit centraliza administración de claves y operaciones | APROBADA |  | Bloque 5 |
| D161 | AES-256-GCM mediante implementaciones revisadas | APROBADA |  | Bloque 5 |
| D162 | Cifrado directo de campos y Envelope Encryption documental | APROBADA |  | Bloque 5 |
| D163 | DEK por versión documental protegida mediante OpenBao | APROBADA |  | Bloque 5 |
| D164 | Claves separadas por propósito, dominio y ambiente | APROBADA |  | Bloque 5 |
| D165 | AAD vincula contenido a entidad, versión y campo | APROBADA |  | Bloque 5 |
| D166 | Metadatos operativos restringidos y riesgos residuales documentados | APROBADA |  | Bloque 5 |
| D167 | Índices ciegos HMAC-SHA256 con claves independientes | APROBADA |  | Bloque 5 |
| D168 | Normalización determinista versionada | APROBADA |  | Bloque 5 |
| D169 | Coincidencia exacta inicial en búsquedas cifradas | APROBADA |  | Bloque 5 |
| D170 | Rotación conserva versiones necesarias para recuperación | APROBADA |  | Bloque 5 |
| D171 | Rewrap controlado sin exposición innecesaria del original | APROBADA |  | Bloque 5 |
| D172 | Rotación HMAC con búsqueda compatible durante migración | APROBADA |  | Bloque 5 |
| D173 | Impedir eliminación ordinaria de material criptográfico necesario | APROBADA |  | Bloque 5 |
| D174 | Shamir 3 de 5 como referencia de la PoC | APROBADA |  | Bloque 5 |
| D175 | Respaldos coordinados de Oracle, OpenBao, documentos y configuración | APROBADA |  | Bloque 5 |
| D176 | Restauración aislada independiente de instancias originales | APROBADA |  | Bloque 5 |
| D177 | Reconciliar seguridad para no reactivar permisos revocados | APROBADA |  | Bloque 5 |
| D178 | RPO 15 minutos y RTO 60 minutos como objetivos de laboratorio | APROBADA |  | Bloque 5 |
| D179 | Identidades técnicas independientes y mínimo privilegio criptográfico | APROBADA |  | Bloque 5 |
| D180 | Sin root ordinario, secretos persistidos en claro ni exposición pública | APROBADA |  | Bloque 5 |
| D181 | Auditar operaciones criptográficas sin secretos | APROBADA |  | Bloque 5 |
| D182 | Pruebas de confidencialidad, integridad, rotación y DR | APROBADA |  | Bloque 5 |
| D183 | Trazabilidad requisitos, decisiones, implementación, pruebas y evidencias | APROBADA |  | Bloque 6 |
| D184 | OWASP ASVS, NIST SSDF y referencias sin declarar cumplimiento no verificado | APROBADA |  | Bloque 6 |
| D185 | Auditoría transversal de identidad, autorización, operaciones, administración, criptografía y recuperación | APROBADA |  | Bloque 6 |
| D186 | Append-only, encadenamiento y puntos firmados con custodia independiente | APROBADA |  | Bloque 6 |
| D187 | Sin secretos ni datos judiciales sensibles en logs y evidencias | APROBADA |  | Bloque 6 |
| D188 | Modelo de amenazas, límites de confianza y riesgos residuales | APROBADA |  | Bloque 6 |
| D189 | Pruebas unitarias, integración, seguridad y E2E | APROBADA |  | Bloque 6 |
| D190 | Suite principal de 24 escenarios E2E | APROBADA |  | Bloque 6 |
| D191 | Resultados estructurados, versionados y verificables | APROBADA |  | Bloque 6 |
| D192 | Estados de verificación distinguen fallos, bloqueos, omisiones, pendientes y evidencia obsoleta | APROBADA |  | Bloque 6 |
| D193 | Observatorio independiente con inicio y documentación propios | APROBADA |  | Bloque 6 |
| D194 | Observatorio protegido mediante permisos y políticas | APROBADA |  | Bloque 6 |
| D195 | Madurez basada en evidencias, niveles 0 a 5 y ponderaciones propuestas | APROBADA |  | Bloque 6 |
| D196 | Security Gates objetivos y trazables | APROBADA |  | Bloque 6 |
| D197 | Controles críticos no compensables por promedios | APROBADA |  | Bloque 6 |
| D198 | Demostración integral de diez etapas | APROBADA |  | Bloque 6 |
| D199 | Gobierno del agente: no inventar resultados, omitir controles ni cambiar decisiones sin autorización | APROBADA |  | Bloque 6 |
| D200 | Paquete documental maestro mantenible | APROBADA |  | Bloque 6 |
| D201 | Inventariar, reutilizar y validar avances previos | APROBADA |  | Bloque 6 |
| D202 | Gestionar riesgos, hallazgos, excepciones, responsables y remediación | APROBADA |  | Bloque 6 |

## Puntos a resolver sin reabrir el diseño

- D71: el control de existencia es obligatorio, pero no se aprobó un permiso adicional específico. Modelar la existencia mediante acciones aprobadas y guardas de ancestros; si se requiere nuevo permiso, levantar propuesta.
- D95: justificación obligatoria de rectificación es una propuesta previa no ratificada como regla aislada; conservar auditoría y presentar decisión si el código no la implementa. No eliminar justificaciones existentes.
- El catálogo de 43 tablas es candidato, no una orden de crear 43 objetos. Las tablas criptográficas adicionales y cualquier catálogo de operaciones se evalúan contra el inventario real.
- Los códigos, formatos, índices, librerías y estados concretos que no forman parte de una aprobación explícita son diseño de referencia y deben validarse.
