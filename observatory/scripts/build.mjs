import fs from "node:fs";
import path from "node:path";
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import { loadCatalog } from "./lib/load.mjs";
import { evaluate } from "./lib/evaluate.mjs";
import { findSecretIndicators, stringifyForScript } from "./lib/safe-json.mjs";
import { formatUtcMinus3 } from "./lib/clock.mjs";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");

function readJson(file, fallback) {
  if (!fs.existsSync(file)) return fallback;
  return JSON.parse(fs.readFileSync(file, "utf8"));
}

export function buildObservatory() {
  const catalog = loadCatalog(path.join(root, "data"));
  const secrets = findSecretIndicators(JSON.stringify(catalog));
  if (secrets.length) {
    throw new Error(`El catálogo activó indicadores de secreto: ${secrets.join(", ")}`);
  }
  const generatedAt = formatUtcMinus3(new Date());
  const snapshot = evaluate(catalog, {
    generatedAt,
    discoveries: readJson(path.join(root, ".cache", "discovered.json"), []),
    history: readHistory(path.join(root, "history"))
  });
  snapshot.governance = readJson(path.join(root, "data", "governance.json"), null);
  const governanceSecrets = findSecretIndicators(JSON.stringify(snapshot.governance || {}));
  if (governanceSecrets.length) {
    throw new Error(`La instantánea de gobierno activó indicadores de secreto: ${governanceSecrets.join(", ")}`);
  }
  const dist = path.join(root, "dist");
  fs.mkdirSync(dist, { recursive: true });
  compileTailwind(dist);
  copyVendors(dist);
  copyFigures(dist);
  fs.copyFileSync(path.join(root, "src", "index.html"), path.join(dist, "index.html"));
  fs.copyFileSync(path.join(root, "src", "app.js"), path.join(dist, "app.js"));
  fs.copyFileSync(path.join(root, "src", "governance.js"), path.join(dist, "governance.js"));
  const payload = stringifyForScript(snapshot);
  if (payload.includes("</")) throw new Error("El JSON embebido no quedó neutralizado.");
  fs.writeFileSync(path.join(dist, "data.js"), `window.OBSERVATORY_SNAPSHOT = ${payload};\n`);
  fs.writeFileSync(path.join(dist, "LEEME.txt"), leeme(snapshot));
  return snapshot;
}

function compileTailwind(dist) {
  const cli = path.join(root, "node_modules", "@tailwindcss", "cli", "dist", "index.mjs");
  const result = spawnSync(process.execPath, [
    cli,
    "--input", path.join(root, "src", "tailwind.css"),
    "--output", path.join(dist, "styles.css"),
    "--minify"
  ], { cwd: root, encoding: "utf8" });
  if (result.status !== 0) {
    throw new Error(result.stderr || result.stdout || "Tailwind no compiló");
  }
}

function copyFigures(dist) {
  const from = path.join(root, "..", "imagenes");
  const to = path.join(dist, "imagenes");
  if (!fs.existsSync(from)) return;
  fs.mkdirSync(to, { recursive: true });
  for (const name of fs.readdirSync(from)) {
    if (!name.endsWith(".svg")) continue;
    fs.copyFileSync(path.join(from, name), path.join(to, name));
  }
}

function copyVendors(dist) {
  const vendor = path.join(dist, "vendor");
  fs.mkdirSync(vendor, { recursive: true });
  fs.copyFileSync(
    path.join(root, "node_modules", "echarts", "dist", "echarts.min.js"),
    path.join(vendor, "echarts.min.js")
  );
  fs.copyFileSync(
    path.join(root, "node_modules", "lucide", "dist", "umd", "lucide.min.js"),
    path.join(vendor, "lucide.min.js")
  );
}

function readHistory(dir) {
  if (!fs.existsSync(dir)) return [];
  return fs.readdirSync(dir)
    .filter((name) => name.endsWith(".json"))
    .sort()
    .map((name) => JSON.parse(fs.readFileSync(path.join(dir, name), "utf8")));
}

function leeme(snapshot) {
  return [
    "Observatorio UNIJUD",
    `Generado: ${snapshot.meta.generatedAt}`,
    "Abrir index.html en el navegador o ejecutar observatory:serve.",
    "Esta regeneración no ejecuta las pruebas de la PoC.",
    `Veredicto de gates: ${snapshot.verdict.value}`
  ].join("\r\n");
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const snapshot = buildObservatory();
  console.log(`Observatorio generado: ${snapshot.meta.generatedAt}. Veredicto ${snapshot.verdict.value}.`);
}
