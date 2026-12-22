import fs from "node:fs";

const root = "c:/Projects/CAPJ/PoC_Seguridad";
const testsPath = `${root}/observatory/data/tests.json`;
const evidencePath = `${root}/observatory/data/evidence.json`;
const projectPath = `${root}/observatory/data/project.json`;
const suitesPath = `${root}/observatory/data/suites.json`;
const tests = JSON.parse(fs.readFileSync(testsPath, "utf8"));
const evidence = JSON.parse(fs.readFileSync(evidencePath, "utf8"));
const project = JSON.parse(fs.readFileSync(projectPath, "utf8"));
const suites = JSON.parse(fs.readFileSync(suitesPath, "utf8"));

const states = {
  "SEC-001": ["VERIFICADO", "Anónimo en el modelo: 401 vacío. 2026-12-21T20:34:04Z."],
  "SEC-002": ["VERIFICADO", "Consulta autenticada del modelo: 200. 2026-12-21T20:34:04Z."],
  "SEC-003": ["FALLIDO", "consulta-demo recibió 200 sobre C-310-2026. El criterio pide 403 vacío."],
  "SEC-004": ["VERIFICADO", "Lector civil sobre C-310-2026: 200."],
  "SEC-005": ["VERIFICADO", "Otro tribunal antes del grant: 403 vacío."],
  "SEC-006": ["VERIFICADO", "Sin permiso: 403 vacío. Documento nuevo autorizado: 200. Sobres viejos de C-310-2026: 503."],
  "SEC-007": ["VERIFICADO", "Consulta asignando rol: 403 vacío."],
  "SEC-008": ["VERIFICADO", "Grant y acceso en la misma sesión: 204 y 200."],
  "SEC-009": ["VERIFICADO", "Tras 65 segundos el grant de un minuto respondió 403 vacío."],
  "SEC-010": ["VERIFICADO", "Tras revocar: 403 vacío."],
  "SEC-011": ["VERIFICADO", "Auto-otorgamiento: 403 vacío."],
  "SEC-012": ["VERIFICADO", "Consulta delegando: 403 vacío."],
  "SEC-013": ["VERIFICADO", "Logout 204 y la llamada siguiente 401 vacío."],
  "SEC-014": ["VERIFICADO", "Mutación sin CSRF: 403 vacío."],
  "SEC-015": ["FALLIDO", "El alta aceptó un campo tribunal extra y respondió 201."],
  "SEC-016": ["VERIFICADO", "La identidad enviada por el cliente no asigna el rol: 403 vacío."],
  "SEC-017": ["PARCIAL", "Blob de 73 bytes sin el marcador en claro. No se abrió la cuenta de runtime."],
  "SEC-018": ["VERIFICADO", "Byte alterado: 503 vacío. Byte restaurado: descarga 200."],
  "SEC-019": ["NO_EJECUTADO", "El arranque exige la KEK vigente. No se forzó un proveedor ausente."],
  "SEC-020": ["VERIFICADO", "Simulación sin permiso: 403 vacío."],
  "SEC-021": ["VERIFICADO", "Simulación con permiso: 200."],
  "SEC-022": ["VERIFICADO", "Consulta en pesquisa con Fetch Metadata: 403 vacío."],
  "SEC-023": ["VERIFICADO", "Auditor con Fetch Metadata: 200. Sin esas cabeceras: 403 vacío."],
  "SEC-024": ["PARCIAL", "Surefire aprobó el rollback del grant. No se repitió el fallo forzado en el contenedor."],
  "SEC-025": ["VERIFICADO", "El intento 21 respondió 429 vacío y, tras 61 s, el login válido respondió 204."],
  "SEC-026": ["VERIFICADO", "Revisión estática del frontend: 57 archivos, PASS."],
  "SEC-027": ["NO_EJECUTADO", "POST autenticado a posesion/desafio: 404. No hay desafío reutilizable."],
  "SEC-028": ["VERIFICADO", "Ruta no catalogada con sesión: 403 vacío."],
  "SEC-029": ["VERIFICADO", "Cierre de rol durante la sesión: 200, 204, 403 y restauración 204."],
  "SEC-030": ["VERIFICADO", "Administrador sin descarga: 403 vacío."],
  "SEC-031": ["VERIFICADO", "Revocaciones concurrentes 204 y 409; la consulta siguiente 403 vacío."],
  "SEC-032": ["FALLIDO", "UNIJUD_APP actualizó y borró una fila; se revirtió. AUDIT_WRITER recibió ORA-01031."],
  "SEC-033": ["NO_EJECUTADO", "No se rotó la KEK del PDB en uso."],
  "SEC-034": ["PARCIAL", "La sesión previa murió con 401 y la bitácora persistió. El grant activo no sobrevivió."],
  "SEC-035": ["NO_EJECUTADO", "No hay interruptor de repositorio de permisos en el contenedor."],
  "SEC-036": ["VERIFICADO", "Alta 201, RIT repetido 409 y consulta 403."],
  "SEC-037": ["VERIFICADO", "Reserva de tribunal 200 y consulta 403."]
};

for (const test of tests) {
  const row = states[test.id];
  if (!row) continue;
  test.estado = row[0];
  test.clasificacion = `${row[1]} Evidencia evidence/authorization/sec-full-2026-12-21/RESUMEN.md.`;
  test.provenance = "extraido";
  test.source = "evidence/authorization/sec-full-2026-12-21/RESUMEN.md";
  if (!test.evidenceIds.includes("EV-SEC-FULL-20261221")) test.evidenceIds.push("EV-SEC-FULL-20261221");
}

const entry = {
  id: "EV-SEC-FULL-20261221",
  type: "matriz_sec",
  tool: "curl, Docker y sqlplus",
  command: "pwsh evidence/authorization/sec-full-2026-12-21/run.ps1 y las sondas posteriores del mismo directorio",
  path: "evidence/authorization/sec-full-2026-12-21/RESUMEN.md",
  result: "Corrida 2026-12-21T20:34:04Z a 2026-12-21T20:51:00Z. Fallaron SEC-003, SEC-015 y SEC-032. Quedaron parciales SEC-017, SEC-024 y SEC-034. Sin ejecutar SEC-019, SEC-027, SEC-033 y SEC-035.",
  executedAt: "2026-12-21T20:51:00Z",
  revision: "a4ea243 con cambios locales; no se creó commit",
  environment: "Docker Desktop, unijud-app, Oracle UNIJUDPDB, observatorio y OpenBao sellado",
  toolVersion: "Java 25, Spring Boot 4.0.10, PowerShell 7",
  owner: "equipo de la PoC",
  controlIds: ["T01", "T04", "T05", "T07", "T08", "T09"],
  sha256: null,
  validation: "sec_live_docker_20261221",
  vigencia: "CORTE_ACTUAL",
  provenance: "extraido",
  source: "evidence/authorization/sec-full-2026-12-21/RESUMEN.md"
};
if (!evidence.some((item) => item.id === entry.id)) evidence.push(entry);

project.note = "Corrida SEC en vivo el 2026-12-21T20:51:00Z contra Docker. Surefire del árbol: 73 pruebas, 0 fallos, 0 errores, 1 omitida. Fallaron SEC-003, SEC-015 y SEC-032. Parciales: SEC-017, SEC-024 y SEC-034. Sin ejecutar: SEC-019, SEC-027, SEC-033 y SEC-035. No hay revisión independiente.";
project.revision.label = "a4ea243 · árbol actual con cambios locales";
project.revision.detail = "La corrida SEC de 2026-12-21 usa el HEAD a4ea243 más los cambios locales no confirmados. No se creó commit.";

const suite = {
  id: "SUITE-SEC-DOCKER-20261221",
  tool: "curl, Docker y sqlplus",
  xmlImported: false,
  executedAt: "2026-12-21T20:51:00Z",
  passed: 27,
  failed: 3,
  errors: 0,
  omitted: 7,
  tests: 37,
  mavenExit: null,
  environment: "Docker Desktop, unijud-app, Oracle UNIJUDPDB",
  revision: "a4ea243 con cambios locales",
  provenance: "ejecutado",
  source: "evidence/authorization/sec-full-2026-12-21/RESUMEN.md"
};
if (!suites.some((item) => item.id === suite.id)) suites.unshift(suite);

fs.writeFileSync(testsPath, `${JSON.stringify(tests, null, 2)}\n`);
fs.writeFileSync(evidencePath, `${JSON.stringify(evidence, null, 2)}\n`);
fs.writeFileSync(projectPath, `${JSON.stringify(project, null, 2)}\n`);
fs.writeFileSync(suitesPath, `${JSON.stringify(suites, null, 2)}\n`);
console.log("catalogo actualizado");
