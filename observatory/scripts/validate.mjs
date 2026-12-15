import path from "node:path";
import { fileURLToPath } from "node:url";
import { loadCatalog } from "./lib/load.mjs";
import { evaluate } from "./lib/evaluate.mjs";
import { findSecretIndicators } from "./lib/safe-json.mjs";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const catalog = loadCatalog(path.join(root, "data"));
const secrets = findSecretIndicators(JSON.stringify(catalog));
const snapshot = evaluate(catalog, { generatedAt: "2026-12-10T00:00:00Z", history: [] });
const problems = [];
if (secrets.length) problems.push(`secretos: ${secrets.join(", ")}`);
if (snapshot.maturity.average !== null) problems.push("hay un promedio de madurez");
if (snapshot.verdict.value === "APTO" && snapshot.gates.some((gate) => gate.calculatedStatus !== "APROBADO")) problems.push("veredicto apto con gates abiertos");
if (snapshot.verdict.value === "APTO PARA PRUEBA") {
  const technicalOpen = snapshot.gates.filter((gate) => gate.id !== "G8" && gate.calculatedStatus !== "APROBADO");
  if (technicalOpen.length) problems.push("veredicto de prueba con gates técnicos abiertos");
}
if (snapshot.issues.length) problems.push(`referencias rotas: ${snapshot.issues.length}`);
const broken = snapshot.gates.filter((gate) => !["APROBADO", "FALLIDO", "BLOQUEADO", "NO EVALUADO"].includes(gate.calculatedStatus));
if (broken.length) problems.push("estado de gate desconocido");
if (problems.length) {
  console.error(problems.join("\n"));
  process.exit(1);
}
console.log(`Catálogo válido. Gates: ${snapshot.gates.map((gate) => `${gate.id} ${gate.calculatedStatus}`).join(", ")}.`);
