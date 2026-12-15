# Estrategia de pruebas y catálogo de escenarios

D138,D158,D182,D189–D192. Pruebas unitarias del núcleo sin infraestructura; integración real Oracle/OpenBao/backend; API y E2E Angular; seguridad de código/dependencias/secretos; DR en entorno aislado. Datos ficticios, fixtures reproducibles y reloj controlado en pruebas de vigencia. Mocks no acreditan E2E. `catalogos/pruebas.csv` contiene los escenarios y expectativas de toda la conversación, con trazabilidad orientativa; no resultados reales.

## Capas y herramientas candidatas

| Capa | Herramientas posibles | Aceptación |
|---|---|---|
| Unitarias | JUnit, Mockito, parametrizadas/property-based | Tabla de verdad, orden de reglas, ámbito, condiciones, límites temporales, proyección. |
| Integración | Spring Boot Test, Oracle/OpenBao reales, Docker/Testcontainers según entorno | Constraints, transacciones, revisión, AAD, HMAC, fallos y auditoría. |
| API/E2E | REST Assured, Playwright | UI y llamadas directas; fixtures de usuarios/causas/roles. Verificar respuesta real, ausencia de campos y side effects. |
| Seguridad | Semgrep, OSV-Scanner, Gitleaks, CycloneDX, Trivy, OWASP ZAP en laboratorio | SAST/SCA, secretos, SBOM, imagen y DAST; analizar aplicabilidad, no ignorar críticos. |
| DR / rendimiento | Scripts existentes, métricas, k6 opcional | Restore aislado y tiempos medidos; memoria/latencia según objetivo, sin inventar umbrales de carga. |

No reemplazar herramientas equivalentes existentes. Maven no es el foco central de seguridad funcional, pero evaluar vulnerabilidades aplicables de build y runtime. Conservar identificadores previos de pruebas y gates mediante mapeo.

## Fixtures mínimos

Dos tribunales y competencias, juez con alcance global y juez limitado, ingresador, tramitador, consultor, AS/ASE/AT/auditor, segundo aprobador independiente. Causas nuevas y antiguas, una sin ALLOW para consultor, autorización individual/colectiva/global, DENY total y parcial, documento reservado, campo personal restringido, regla temporal y revocada, persona con dos versiones de nombre, documento versionado, grupos cambiantes. Permisos exactamente según matriz; autorizaciones de fixtures explícitas y trazables. No usar identidades reales. Diferenciar roles de permisos y no convertir usuario con acceso global en superusuario.

## Ejecución y evidencia

1. Verificar entorno y datos; registrar commit, versiones, seed, revisión y configuración no secreta.
2. Ejecutar tests por capas y suite de 24 escenarios E2E. Probar tanto autorizaciones como denegaciones; comprobar que en denegación no se llama a decrypt y que respuesta no filtra existencia. Para exportación y búsqueda verificar campos, conteos, filtros y paginación. Para concurrencia usar barreras controladas y expiración sin job. Para integridad probar swaps, ciclos, solapamientos y rollback. Para DR no dañar original.
3. Registrar esperado, observado, artifacts, exit code, duración y estado. Estados: NOT_EXECUTED, RUNNING, PASSED, FAILED, BLOCKED, SKIPPED, STALE. Bloqueado/omitido/obsoleto no cuenta como aprobado. Importar evidencia previa válida; invalidar selectivamente si cambio afecta control.
4. Relacionar test→decisión→requisito→gate→evidencia y actualizar observatorio. No declarar cobertura completa sin inventario de escenarios y endpoints. Fallos críticos bloquean aceptación aunque otras pruebas pasen.

## Suite principal E2E

Ver las 24 filas E2E-01–24 en el catálogo. Las suites AUT, BUS, PER, ADM, MOT, BD, CRI y DR complementan la aceptación. La criticidad exacta de cada prueba debe mapearse con gates y riesgo; mientras no se apruebe otro criterio, tratar todos los 24 escenarios principales como requeridos para cierre. No reducir suite por fecha límite. Si no se ejecuta, registrar BLOCKED/NOT_EXECUTED y demo parcial explícita.

| ID | Escenario | Resultado esperado | Decisiones |
|---|---|---|---|
| E2E-01 | Ingresador crea causa restringida | Persistencia cifrada y sin lectura implícita | D128,D159 |
| E2E-02 | Juez con ALLOW global consulta causas | Acceso permitido incluidas nuevas causas | D62,D63 |
| E2E-03 | Consultor sin ALLOW busca causa | No descubre existencia | D126,D133 |
| E2E-04 | Usuario parcialmente autorizado consulta causa | Respuesta solo campos permitidos | D137 |
| E2E-05 | Documento con restricción específica | Acceso directo denegado | D125,D126 |
| E2E-06 | Administrador TI sin autorización judicial | Sin acceso a contenido incluida exportación | D105,D120 |
| E2E-07 | Admin tribunal otorga acceso | Válido dentro de ámbito | D111,D115 |
| E2E-08 | Admin intenta beneficiarse de cambio | Doble control obligatorio | D112,D113,D114 |
| E2E-09 | ALLOW individual contradice DENY colectivo | DENY prevalece | D25,D123 |
| E2E-10 | Autorización temporal expira | Acceso denegado sin otra autorización | D132 |
| E2E-11 | Revocación durante sesión activa | Nuevas solicitudes denegadas según política | D129,D132 |
| E2E-12 | Persona cambia nombre legalmente | Causas anteriores conservan identidad histórica | D84,D143,D144 |
| E2E-13 | Buscar identidad histórica | Solo causas y relaciones autorizadas | D99,D133 |
| E2E-14 | Inspección directa Oracle | Datos sensibles cifrados | D159 |
| E2E-15 | OpenBao no disponible | Operaciones dependientes bloqueadas | D135,D160 |
| E2E-16 | Motor de políticas no disponible | Fail Closed | D135 |
| E2E-17 | Rotación criptográfica | Información histórica recuperable | D170,D171 |
| E2E-18 | Restaurar Oracle + OpenBao | Recuperación integral aislada | D175,D176 |
| E2E-19 | Restaurar permisos antiguos | No se reactiva acceso indebido | D177 |
| E2E-20 | Auditoría de operación completa | Trazabilidad desde solicitud a resultado | D183,D185,D186 |
| E2E-21 | Exportación masiva | Doble aprobación y filtro efectivo | D114,D120 |
| E2E-22 | Búsqueda por campo restringido | No revela coincidencias no autorizadas | D69,D133 |
| E2E-23 | Fallo persistencia auditoría | Operación protegida no completada | D136 |
| E2E-24 | Revocación durante descarga | Detener entrega restante al detectar revocación | D132 |
