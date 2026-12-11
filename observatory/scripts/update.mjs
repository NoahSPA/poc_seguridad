import fs from "node:fs";
import path from "node:path";
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import { buildObservatory } from "./build.mjs";
import { fileStamp, formatUtcMinus3 } from "./lib/clock.mjs";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const repo = path.resolve(root, "..");
const skip = new Set(["node_modules", "dist", "target", ".tools", ".poc", ".git", "history", ".cache", "export"]);

function walk(dir, acc) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (skip.has(entry.name)) continue;
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(full, acc);
    else if (/\.(md|json|csv|java|yaml|yml)$/.test(entry.name)) {
      acc.push(path.relative(repo, full).replaceAll("\\", "/"));
    }
  }
}

const found = [];
for (const folder of ["evidence", "docs", "backend/src/main/java", "backend/src/test/java", "docker"]) {
  const absolute = path.join(repo, folder);
  if (fs.existsSync(absolute)) walk(absolute, found);
}
const dataDir = path.join(root, "data");
const mentioned = fs.readdirSync(dataDir)
  .filter((name) => name.endsWith(".json"))
  .map((name) => fs.readFileSync(path.join(dataDir, name), "utf8"))
  .join("\n");
const unlisted = found.filter((file) => !mentioned.includes(file));
const cache = path.join(root, ".cache");
fs.mkdirSync(cache, { recursive: true });
fs.writeFileSync(path.join(cache, "discovered.json"), JSON.stringify({
  generatedAt: formatUtcMinus3(new Date()),
  note: "Lista de rutas. No se leyó el contenido ni se ejecutó nada encontrado en los archivos.",
  unlisted
}, null, 2));

const snapshot = buildObservatory();
const historyDir = path.join(root, "history");
fs.mkdirSync(historyDir, { recursive: true });
const stamp = fileStamp(snapshot.meta.generatedAt);
fs.writeFileSync(path.join(historyDir, `${stamp}.json`), JSON.stringify({
  generatedAt: snapshot.meta.generatedAt,
  kind: "regeneracion",
  reranPocTests: false,
  verdict: snapshot.verdict.value,
  indicators: snapshot.indicators,
  gates: snapshot.gates.map((gate) => ({ id: gate.id, status: gate.calculatedStatus })),
  maturity: snapshot.maturity.dimensions.map((item) => ({ id: item.id, level: item.level }))
}, null, 2));
buildObservatory();
console.log(`Actualización lista. Rutas no citadas en el catálogo: ${unlisted.length}. No se ejecutaron pruebas de la PoC.`);
if (spawnSync("git", ["rev-parse", "--is-inside-work-tree"], { cwd: repo, encoding: "utf8" }).status !== 0) {
  console.log("Sigue sin repositorio Git.");
}
