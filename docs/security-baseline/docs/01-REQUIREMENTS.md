# Requerimientos y aceptación

Los siguientes IDs de requisito son nuevos identificadores de trazabilidad, no decisiones adicionales. Deben vincularse a rutas reales y pruebas.

| ID | Requisito | Decisiones | Evidencia principal |
|---|---|---|---|
| RF-01 | Autenticar usuario activo, asignaciones y permisos configurables por ámbito/vigencia. | D100–D109,D129 | MOT-07, G02 |
| RF-02 | Crear causa restringida sin lectura implícita; registrar antecedentes iniciales autorizados. | D14,D128 | E2E-01 |
| RF-03 | Listar, buscar y visualizar por permiso independiente, sin descubrir causas ajenas. | D67–D70,D126,D133 | E2E-03,E2E-22 |
| RF-04 | ALLOW explícito por usuario/rol/grupo/tribunal, ámbito particular o transversal, causas futuras. | D22,D61–D63,D149 | E2E-02, AUT-02/03 |
| RF-05 | DENY prevalece; reserva granular total/parcial, heredable, por acción y campo. | D25–D29,D125,D126 | E2E-04/05/09 |
| RF-06 | Reglas temporales, programadas, condicionales y por estado; conservar historial. | D42–D47,D147 | AUT-08/09,E2E-10 |
| RF-07 | Delegación por ámbito, Maker-Checker y prevención de escalada. | D110–D119 | E2E-07/08, ADM-01–11 |
| RF-08 | Exportación y descarga independientes, proyección autorizada y doble control masivo. | D68,D120 | E2E-06/21/24 |
| RF-09 | Separar personas/usuarios; conservar identidad civil/procesal histórica y rectificaciones explícitas. | D76–D99,D143,D144 | E2E-12/13 |
| RF-10 | Versionamiento causa/documento y referencias consistentes. | D142,D145,D146 | BD-04–10 |
| RF-11 | Buscar datos cifrados por coincidencia exacta; controlar criterios, filtros, conteos y orden. | D133,D167–D169 | BUS-01–12,E2E-22 |
| RF-12 | Cifrar campos y documentos, AAD e integridad, rotación y rewrap. | D159–D173 | CRI-01–15 |
| RF-13 | Recuperar respaldos coordinados sin reactivar acceso revocado. | D174–D178 | DR-01–09,E2E-18/19 |
| RF-14 | Auditar decisiones y acciones, proteger integridad y registros. | D155,D183–D187 | E2E-20/23,G07 |
| RF-15 | Observatorio independiente, protegido, basado en evidencias. | D193–D197 | G10 |
| RNF-01 | Fail Closed ante fallos que impidan decisión segura. | D135,D136 | MOT-11/16,E2E-15/16/23 |
| RNF-02 | Consistencia y revocación en nuevas solicitudes y en curso; sin caché positiva entre solicitudes. | D129–D132,D153 | MOT-08/09,E2E-11/24 |
| RNF-03 | Integridad referencial, mínimo privilegio Oracle y migración no destructiva. | D139–D158 | BD-01–18 |
| RNF-04 | Identidades técnicas, TLS, protección de secretos y separación de ambientes. | D179–D181 | CRI-12–14,G06 |
| RNF-05 | RPO ≤15 min y RTO ≤60 min de laboratorio; integridad del punto restaurado 100%. | D178 | DR-08,G09 |
| RNF-06 | Build reproducible, dependencias, pruebas y trazabilidad. | D183,D184,D189–D202 | G01,G05,G08,G10 |

No hay SLA de latencia, volumen ni disponibilidad de producción aprobado. Medir latencia del PDP, búsquedas, criptografía y memoria de documentos; fijar umbrales adicionales solo con evidencia y aprobación. Definir políticas jurídicas reales, retención y ámbito institucional con la autoridad responsable antes de producción. Roles y clasificaciones son de la PoC, no atribuciones legales oficiales.
