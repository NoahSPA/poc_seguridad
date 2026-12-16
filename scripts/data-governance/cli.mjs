import fs from "node:fs";
import path from "node:path";
import { execFileSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import {
  buildBundle,
  columnBaselineExceptions,
  diffModels,
  fingerprintOf,
  loadSources,
  validateBundle
} from "./engine.mjs";

const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..", "..");

function optionsFrom(root) {
  const base = root || repo;
  return {
    ddlPath: path.join(base, "docs/security-baseline/ddl/01-unijud-app.sql"),
    glossaryPath: path.join(base, "docs/security-baseline/docs/07-DATA-MODEL.md"),
    annotationsPath: path.join(base, "docs/data-governance/annotations.json"),
    exceptionsPath: path.join(base, "docs/data-governance/exceptions.json"),
    deployedPath: path.join(base, "docs/data-governance/deployed-snapshot.json"),
    publishedModelPath: path.join(base, "docs/data-governance/published/model.json"),
    seedPaths: [
      path.join(base, "docs/security-baseline/ddl/03-seed-catalogo.sql"),
      path.join(base, "docs/security-baseline/ddl/05-cuentas-sinteticas.sql")
    ],
    root: base
  };
}

function revisionOf(root) {
  try {
    return execFileSync("git", ["rev-parse", "--short", "HEAD"], { cwd: root, encoding: "utf8" }).trim();
  } catch {
    return null;
  }
}

function readHistory(file) {
  if (!fs.existsSync(file)) return [];
  return JSON.parse(fs.readFileSync(file, "utf8"));
}

function metaFor(root, sources) {
  const historyFile = path.join(root, "docs/data-governance/published/history.json");
  const evidenceFile = path.join(root, "docs/data-governance/evidence/latest.json");
  const evidence = fs.existsSync(evidenceFile) ? JSON.parse(fs.readFileSync(evidenceFile, "utf8")) : null;
  const stat = fs.statSync(sources ? optionsFrom(root).ddlPath : optionsFrom(root).ddlPath);
  return {
    generatedAt: new Date().toISOString(),
    revision: revisionOf(root),
    schemaRevision: stat.mtime.toISOString(),
    verifiedAt: evidence?.verifiedAt || null,
    history: readHistory(historyFile)
  };
}

function sourcesAt(root) {
  return loadSources(optionsFrom(root));
}

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, `${JSON.stringify(value, null, 2)}\n`);
}

function publish(root) {
  const options = optionsFrom(root);
  let sources = sourcesAt(root);
  const events = diffModels(sources.published, sources.model);
  const previous = fingerprintOf(sources.model);
  writeJson(options.publishedModelPath, sources.model);
  sources = sourcesAt(root);
  if (fingerprintOf(sources.model) !== previous) throw new Error("La huella cambió al publicar.");
  const historyFile = path.join(root, "docs/data-governance/published/history.json");
  const history = readHistory(historyFile);
  const last = history.at(-1);
  if (!last || last.fingerprint !== sources.fingerprint) {
    history.push({
      fingerprint: sources.fingerprint,
      previousFingerprint: last?.fingerprint || null,
      recordedAt: new Date().toISOString(),
      revision: revisionOf(root),
      author: null,
      justification: events.length ? "Diferencia estructural entre el modelo publicado y el DDL versionado." : "Inventario inicial del DDL versionado.",
      events
    });
    writeJson(historyFile, history);
  }
  const bundle = buildBundle(sources, { ...metaFor(root), history });
  writeJson(path.join(root, "docs/data-governance/published/glossary.json"), bundle.tables);
  writeJson(path.join(root, "docs/data-governance/published/dictionary.json"), bundle.dictionary);
  writeJson(path.join(root, "docs/data-governance/published/relations.json"), bundle.relations);
  fs.mkdirSync(path.join(root, "docs/data-governance/published"), { recursive: true });
  fs.writeFileSync(path.join(root, "docs/data-governance/published/model.mmd"), `${bundle.erMermaid}\n`);
  writeJson(path.join(root, "observatory/data/governance.json"), bundle);
  return bundle;
}

function validate(root) {
  const sources = sourcesAt(root);
  const bundle = buildBundle(sources, metaFor(root));
  const result = validateBundle(bundle, sources);
  const observatory = path.join(root, "observatory/data/governance.json");
  if (!fs.existsSync(observatory)) result.failures.push("Falta la instantánea del Observatorio.");
  else {
    const published = JSON.parse(fs.readFileSync(observatory, "utf8"));
    if (published.meta?.fingerprint !== sources.fingerprint) {
      result.failures.push("El Observatorio publica una huella distinta del DDL esperado.");
    }
    if (published.indicators?.tables !== sources.model.tables.length) {
      result.failures.push("El indicador de tablas no coincide con el inventario.");
    }
  }
  result.ok = result.failures.length === 0;
  return { result, bundle, sources };
}

const command = process.argv[2];
const root = process.argv.includes("--root") ? process.argv[process.argv.indexOf("--root") + 1] : repo;

if (command === "inventory") {
  const sources = sourcesAt(root);
  console.log(JSON.stringify({ tables: sources.model.tables.length, columns: sources.model.tables.reduce((sum, table) => sum + table.columns.length, 0), fingerprint: sources.fingerprint }, null, 2));
} else if (command === "diff") {
  const sources = sourcesAt(root);
  console.log(JSON.stringify({
    expectedVersusPublished: diffModels(sources.published, sources.model),
    expectedVersusDeployed: sources.deployed ? diffModels(sources.deployed, sources.model) : { estado: "NO_VERIFICADO" }
  }, null, 2));
} else if (command === "generate" || command === "publish") {
  const bundle = publish(root);
  console.log(JSON.stringify({ fingerprint: bundle.meta.fingerprint, tables: bundle.indicators.tables, sync: bundle.indicators.sync }, null, 2));
} else if (command === "seed") {
  const sources = sourcesAt(root);
  const errors = sources.seeds.flatMap((seed) => seed.errors);
  console.log(JSON.stringify({ files: sources.seeds.length, errors, estado: errors.length ? "INCONSISTENTE" : "REVISADO_SIN_EJECUTAR_ORACLE" }, null, 2));
  if (errors.length) process.exit(1);
} else if (command === "validate") {
  const { result } = validate(root);
  console.log(JSON.stringify(result, null, 2));
  if (!result.ok) process.exit(1);
} else if (command === "verify") {
  const { result, bundle } = validate(root);
  const evidence = {
    verifiedAt: new Date().toISOString(),
    revision: revisionOf(root),
    fingerprint: bundle.meta.fingerprint,
    ok: result.ok,
    failures: result.failures,
    deployed: "NO_VERIFICADO",
    limitation: "Esta verificación no abrió una sesión Oracle. El modelo desplegado queda no verificado."
  };
  writeJson(path.join(root, "docs/data-governance/evidence/latest.json"), evidence);
  publish(root);
  console.log(JSON.stringify(evidence, null, 2));
  if (!result.ok) process.exit(1);
} else if (command === "status") {
  const { result, bundle } = validate(root);
  console.log(JSON.stringify({
    sync: bundle.indicators.sync,
    deployed: bundle.deployedState,
    fingerprint: bundle.meta.fingerprint,
    tables: bundle.indicators.tables,
    ok: result.ok,
    failures: result.failures
  }, null, 2));
  if (!result.ok) process.exit(1);
} else if (command === "baseline-exceptions") {
  const sources = sourcesAt(root);
  const bundle = buildBundle(sources, metaFor(root));
  const current = fs.existsSync(optionsFrom(root).exceptionsPath) ? JSON.parse(fs.readFileSync(optionsFrom(root).exceptionsPath, "utf8")) : [];
  const known = new Set(current.map((item) => item.id));
  const extra = columnBaselineExceptions(bundle.dictionary).filter((item) => !known.has(item.id));
  writeJson(optionsFrom(root).exceptionsPath, current.concat(extra));
  console.log(JSON.stringify({ added: extra.length }, null, 2));
} else {
  console.error("Comando: inventory | diff | generate | validate | seed | verify | publish | status | baseline-exceptions");
  process.exit(2);
}
