import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { parseSurefireXml, secIdFromMethod } from "./lib/surefire.mjs";
import { findSecretIndicators } from "./lib/safe-json.mjs";
import { formatUtcMinus3 } from "./lib/clock.mjs";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const repo = path.resolve(root, "..");
const reportDir = path.join(repo, "backend", "target", "surefire-reports");
const runFile = path.join(root, ".cache", "maven-run.json");

function readJson(file) {
  return JSON.parse(fs.readFileSync(file, "utf8").replace(/^\uFEFF/, ""));
}

function writeLines(file, rows) {
  fs.writeFileSync(file, `${JSON.stringify(rows, null, 2)}\n`);
}

if (!fs.existsSync(reportDir)) throw new Error("No existe backend/target/surefire-reports.");
const files = fs.readdirSync(reportDir).filter((name) => /^TEST-.+\.xml$/.test(name)).sort();
if (!files.length) throw new Error("No hay XML de Surefire para importar.");
const run = fs.existsSync(runFile) ? readJson(runFile) : null;
const parsed = files.map((name) => {
  const report = parseSurefireXml(fs.readFileSync(path.join(reportDir, name), "utf8"));
  return { name, ...report };
});
const suites = parsed.flatMap((item) => item.suites);
const cases = parsed.flatMap((item) => item.cases.map((entry) => ({ ...entry, report: item.name })));
const totals = { tests: 0, failures: 0, errors: 0, skipped: 0 };
for (const suite of suites) {
  for (const key of Object.keys(totals)) totals[key] += suite[key] ?? 0;
}
if (totals.tests !== cases.length) {
  throw new Error(`El XML declara ${totals.tests} casos y el adaptador leyó ${cases.length}.`);
}
const byStatus = { passed: 0, failed: 0, error: 0, skipped: 0 };
for (const entry of cases) byStatus[entry.status] += 1;
if (byStatus.failed !== totals.failures || byStatus.error !== totals.errors || byStatus.skipped !== totals.skipped) {
  throw new Error("Los contadores del XML no coinciden con los casos leídos.");
}

const grouped = new Map();
for (const entry of cases) {
  const secId = secIdFromMethod(entry.name);
  entry.secId = secId;
  if (!secId) continue;
  if (!grouped.has(secId)) grouped.set(secId, []);
  grouped.get(secId).push(entry);
}

function xmlEstado(entries) {
  if (!entries?.length) return "SIN_CASO";
  if (entries.some((item) => item.status === "error")) return "ERROR";
  if (entries.some((item) => item.status === "failed")) return "FALLIDO";
  if (entries.every((item) => item.status === "skipped")) return "OMITIDO";
  if (entries.some((item) => item.status === "skipped")) return "PARCIAL";
  return "APROBADO";
}

function estadoDesdeXml(estado) {
  if (estado === "APROBADO") return "VERIFICADO";
  if (estado === "FALLIDO" || estado === "ERROR") return "FALLIDO";
  if (estado === "OMITIDO") return "OMITIDO";
  if (estado === "PARCIAL") return "PARCIAL";
  return "NO_EJECUTADO";
}

const testsPath = path.join(root, "data", "tests.json");
const tests = readJson(testsPath);
const known = new Set(tests.map((item) => item.id));
for (const test of tests) {
  const entries = grouped.get(test.id) || [];
  test.xml = {
    estado: xmlEstado(entries),
    metodos: entries.map((item) => `${item.classname}#${item.name}`),
    provenance: "extraido",
    source: "backend/target/surefire-reports"
  };
  // El estado publicado debe derivarse de una ejecución identificable.
  // Una narrativa o un XML sin caso homónimo no puede cerrar la prueba.
  if (test.id.startsWith("SEC-") || test.id === "GAP-LOG-SECRETS") {
    test.estado = estadoDesdeXml(test.xml.estado);
    if (test.xml.estado === "SIN_CASO") test.provenance = "sin_evidencia";
    else test.provenance = "extraido";
  }
}
const unknown = [...grouped.keys()].filter((id) => !known.has(id));
if (unknown.length) throw new Error(`El XML nombra controles que no están en el catálogo: ${unknown.join(", ")}`);

const duration = cases.reduce((sum, item) => sum + (Number(item.time) || 0), 0);
const imported = {
  id: "SUITE-SUREFIRE",
  tool: "Maven Surefire",
  xmlImported: true,
  executedAt: run?.startedAt ? formatUtcMinus3(run.startedAt) : null,
  finishedAt: run?.finishedAt ? formatUtcMinus3(run.finishedAt) : null,
  command: run?.command || "XML ya presente; esta importación no relanzó Maven",
  mavenExit: Number.isInteger(run?.exit) ? run.exit : null,
  tests: totals.tests,
  passed: byStatus.passed,
  failed: byStatus.failed,
  errors: byStatus.error,
  skipped: byStatus.skipped,
  durationSeconds: Math.round(duration * 1000) / 1000,
  reports: files.map((name) => `backend/target/surefire-reports/${name}`),
  environment: run ? `${run.java}; ${run.maven}; perfil ${run.profile}` : "No consta el proceso que generó el XML",
  revision: "SIN COMMIT",
  provenance: "extraido",
  source: "backend/target/surefire-reports",
  cases: cases.map((item) => {
    const row = {
      report: item.report,
      classname: item.classname,
      name: item.name,
      status: item.status,
      secId: item.secId
    };
    if (item.detail && findSecretIndicators(item.detail).length === 0) row.detail = item.detail;
    return row;
  })
};

const suitesPath = path.join(root, "data", "suites.json");
const suiteRows = readJson(suitesPath).filter((item) => item.id !== "SUITE-SUREFIRE");
suiteRows.push(imported);
writeLines(suitesPath, suiteRows);

const gapsPath = path.join(root, "data", "tool-gaps.json");
const gaps = readJson(gapsPath);
for (const gap of gaps) {
  if (gap.id === "TOOL-SUREFIRE-XML") {
    gap.estado = "IMPORTADO";
    gap.note = `${totals.tests} casos en el XML: ${byStatus.passed} aprobados, ${byStatus.failed} fallos, ${byStatus.error} errores, ${byStatus.skipped} omitidos. El adaptador no copia mensajes ni propiedades.`;
    gap.provenance = "extraido";
    gap.source = "backend/target/surefire-reports";
  }
  if (gap.id === "TOOL-JACOCO") {
    gap.note = "clean test no dejó reporte JaCoCo. backend/pom.xml no declara el plugin.";
    gap.provenance = "extraido";
    gap.source = "backend/pom.xml";
  }
}
writeLines(gapsPath, gaps);

const withoutCase = tests
  .filter((item) => item.id.startsWith("SEC-") && item.xml.estado === "SIN_CASO")
  .map((item) => item.id);
const inconsistenciesPath = path.join(root, "data", "inconsistencies.json");
const inconsistencies = readJson(inconsistenciesPath).filter((item) => item.id !== "INC-SEC-XML");
const narrative = inconsistencies.find((item) => item.id === "INC-XML");
if (narrative) {
  narrative.detail = `Los informes narran 43 pruebas. El XML importado de esta ejecución cuenta ${totals.tests} casos, ${byStatus.passed} aprobados, ${byStatus.failed} fallos, ${byStatus.error} errores y ${byStatus.skipped} omitidos. La cifra narrativa se conserva.`;
  narrative.provenance = "extraido";
  narrative.source = "backend/target/surefire-reports";
}
if (withoutCase.length) {
  inconsistencies.push({
    id: "INC-SEC-XML",
    title: "Controles verificados en la matriz sin caso Surefire homónimo",
    detail: `${withoutCase.join(", ")} quedan NO_EJECUTADO. Esta ejecución no tiene un método cuyo nombre empiece por su identificador, así que el XML no los confirma.`,
    provenance: "extraido",
    source: "backend/target/surefire-reports"
  });
}
writeLines(inconsistenciesPath, inconsistencies);
writeLines(testsPath, tests);

const projectPath = path.join(root, "data", "project.json");
const project = readJson(projectPath);
const command = run?.command || "mvn test";
const profile = run?.profile || "no registrado";
project.note = `${command} se ejecutó el ${run?.finishedAt ? formatUtcMinus3(run.finishedAt) : "instante no registrado"} con perfil ${profile}. Surefire XML importado: ${totals.tests} casos, ${byStatus.passed} aprobados, ${byStatus.failed} fallos, ${byStatus.error} errores, ${byStatus.skipped} omitidos. El estado de cada SEC se deriva del XML solo cuando existe un método cuyo nombre lleva ese identificador; sin caso queda NO_EJECUTADO.`;
fs.writeFileSync(projectPath, `${JSON.stringify(project, null, 2)}\n`);

console.log(JSON.stringify({
  files: files.length,
  ...totals,
  byStatus,
  mapped: grouped.size,
  withoutCase
}));
