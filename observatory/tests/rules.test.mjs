import assert from "node:assert/strict";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { evaluate, evaluateRule } from "../scripts/lib/evaluate.mjs";
import { loadCatalog } from "../scripts/lib/load.mjs";
import { findSecretIndicators, stringifyForScript } from "../scripts/lib/safe-json.mjs";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const catalog = loadCatalog(path.join(root, "data"));
const snapshot = evaluate(catalog, { generatedAt: "2026-12-10T20:00:00Z", history: [] });

assert.equal(snapshot.verdict.value, "NO APTO");
assert.equal(snapshot.maturity.average, null);
assert.equal(snapshot.issues.length, 0);
assert.equal(snapshot.gates.find((gate) => gate.id === "G3").calculatedStatus, "APROBADO");
assert.equal(snapshot.gates.find((gate) => gate.id === "G4").calculatedStatus, "NO EVALUADO");
assert.equal(snapshot.gates.find((gate) => gate.id === "G5").calculatedStatus, "NO EVALUADO");
assert.equal(snapshot.gates.find((gate) => gate.id === "G7").calculatedStatus, "APROBADO");
assert.equal(snapshot.indicators.find((item) => item.id === "asvs-met").value, 0);
assert.ok(snapshot.tallies.tests.NO_EJECUTADO > 0);
assert.equal(snapshot.tallies.tests.FALLIDO, 0);
assert.equal(snapshot.maturity.criticalMinimum <= 2, true);
assert.equal(catalog.measurements.find((item) => item.id === "MEAS-DECRYPT-P95").provenance, "inferido");
assert.equal(catalog.useCases.find((item) => item.id === "UC-01").estado, "VERIFICADO");
assert.equal(catalog.useCases.some((item) => item.obligatorio && item.estado === "NO APLICABLE"), false);
assert.equal(findSecretIndicators(JSON.stringify(catalog)).length, 0);
assert.equal(stringifyForScript({ html: "</script>" }).includes("</"), false);

const inferred = evaluateRule(
  { kind: "measurementThreshold", measurementId: "M", metric: "p95_ms", operator: "<=", threshold: 10 },
  { requirements: [] },
  { measurements: new Map([["M", { provenance: "inferido", metric: "p95_ms", value: 1 }]]) }
);
assert.equal(inferred.result, "MISSING");

const historyGap = evaluate(catalog, { generatedAt: "2026-12-10T20:00:00Z", history: [] });
assert.equal(historyGap.history.length, 0);
