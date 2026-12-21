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
assert.equal(snapshot.gates.find((gate) => gate.id === "G8").calculatedStatus, "NO EVALUADO");
assert.equal(snapshot.gates.find((gate) => gate.id === "G8").criteria.find((item) => item.id === "G8-HUMAN").result, "MISSING");
assert.equal(snapshot.maturity.average, null);
assert.equal(snapshot.issues.length, 0);
assert.equal(snapshot.gates.find((gate) => gate.id === "G1").calculatedStatus, "NO EVALUADO");
assert.equal(snapshot.gates.find((gate) => gate.id === "G3").calculatedStatus, "APROBADO");
assert.equal(snapshot.gates.find((gate) => gate.id === "G4").calculatedStatus, "NO EVALUADO");
assert.equal(catalog.controls.find((control) => control.id === "T11").estado, "NO EVALUADO");
assert.equal(snapshot.tallies.vulnerabilities.alta, 2);
const gate5 = snapshot.gates.find((gate) => gate.id === "G5");
assert.equal(gate5.calculatedStatus, "NO EVALUADO");
const failedSupply = structuredClone(catalog);
failedSupply.supplyScope.result = { status: "FALLIDO", errors: ["Falta evidencia de aislamiento."] };
assert.equal(evaluate(failedSupply, { history: [] }).gates.find((gate) => gate.id === "G5").calculatedStatus, "FALLIDO");
assert.equal(snapshot.gates.find((gate) => gate.id === "G7").calculatedStatus, "APROBADO");
assert.equal(snapshot.indicators.find((item) => item.id === "asvs-met").value, 21);
const threatById = Object.fromEntries(snapshot.threatMatrix.items.map((item) => [item.id, item]));
assert.equal(snapshot.threatMatrix.items.length, 10);
assert.equal(threatById.A05.probability, 4);
assert.equal(threatById.A05.impact, 5);
assert.equal(threatById.A05.band, "crítico");
assert.equal(threatById.A01.probability, 4);
assert.equal(threatById.A04.probability, 4);
assert.equal(threatById.A04.impact, 5);
assert.equal(threatById.A09.probability, 4);
assert.equal(threatById.A09.product, 16);
assert.equal(threatById.A09.band, "crítico");
assert.equal(threatById.A09.coverageStatus, "PARCIAL");
assert.match(threatById.A09.gap, /Telemetría|colectores/);
assert.equal(threatById.A10.probability, 4);
assert.ok(snapshot.threatMatrix.items.every((item) => item.product === item.probability * item.impact));
assert.equal(catalog.tests.find((test) => test.id === "GAP-LOG-SECRETS").estado, "NO_EJECUTADO");
assert.ok(snapshot.tallies.tests.NO_EJECUTADO > 0);
assert.equal(snapshot.tallies.tests.FALLIDO, 0);
assert.equal(snapshot.maturity.dimensions.find((dimension) => dimension.pillarId === "F").level, 2);
assert.equal(snapshot.maturity.criticalMinimum, 2);
assert.equal(catalog.measurements.find((item) => item.id === "MEAS-DECRYPT-P95").provenance, "inferido");
assert.equal(catalog.useCases.find((item) => item.id === "UC-01").estado, "VERIFICADO");
const g3 = snapshot.gates.find((gate) => gate.id === "G3");
assert.equal(g3.criteria.length, catalog.useCases.length);
assert.equal(g3.criteria[0].id, "UC-01");
assert.equal(g3.criteria[0].text, "UC-01 Consulta de causa");
assert.equal(g3.criteria[0].result, "PASS");
assert.equal(g3.criteria.find((item) => item.id === "UC-08").result, "PASS");
assert.equal(g3.criteria.find((item) => item.id === "UC-16").result, "PASS");
assert.equal(g3.criteria.find((item) => item.id === "UC-10").mandatory, false);
assert.equal(g3.criteria.some((item) => item.text.includes(" a ")), false);
assert.equal(catalog.useCases.some((item) => item.obligatorio && item.estado === "NO APLICABLE"), false);
assert.equal(findSecretIndicators(JSON.stringify(catalog)).length, 0);
for (const id of ["DOCKER", "FRONT", "BACK", "DATOS", "OBSERVATORY"]) {
  const section = catalog.guides.find((item) => item.id === id);
  assert.equal(section.provenance, "declarado");
  assert.equal(section.source, "docs/operations/GUIA-RAPIDA.md");
  assert.ok(section.steps.length >= 1);
  section.steps.forEach((step, index) => {
    assert.equal(step.n, index + 1);
    assert.ok(step.title && step.action && step.done);
  });
}
assert.equal(stringifyForScript({ html: "</script>" }).includes("</"), false);

const inferred = evaluateRule(
  { kind: "measurementThreshold", measurementId: "M", metric: "p95_ms", operator: "<=", threshold: 10 },
  { requirements: [] },
  { measurements: new Map([["M", { provenance: "inferido", metric: "p95_ms", value: 1 }]]) }
);
assert.equal(inferred.result, "MISSING");

const historyGap = evaluate(catalog, { generatedAt: "2026-12-10T20:00:00Z", history: [] });
assert.equal(historyGap.history.length, 0);

const withoutReport = structuredClone(catalog);
withoutReport.supplyScope.result = null;
withoutReport.crypto.execution = null;
const withoutReportSnapshot = evaluate(withoutReport, { history: [] });
assert.equal(withoutReportSnapshot.gates.find((gate) => gate.id === "G5").calculatedStatus, "NO EVALUADO");
assert.notEqual(withoutReportSnapshot.verdict.value, "APTO");
