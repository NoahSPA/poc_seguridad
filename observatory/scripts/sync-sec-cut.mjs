import fs from "node:fs";
import path from "node:path";

const root = path.resolve(import.meta.dirname, "../..");
const resultFile = path.join(root, "evidence/authorization/negative-matrix/resultado.json");
const testsFile = path.join(root, "observatory/data/tests.json");
const result = JSON.parse(fs.readFileSync(resultFile, "utf8"));
const tests = JSON.parse(fs.readFileSync(testsFile, "utf8"));
const bySec = new Map();
for (const item of result.secResultados ?? []) {
  const previous = bySec.get(item.secId);
  if (!previous || item.estado === "VERIFICADO" || (item.estado === "FALLIDO" && previous.estado === "NO APLICABLE")) bySec.set(item.secId, item);
}
for (const test of tests) {
  const item = bySec.get(test.id);
  if (!item) {
    test.estado = "NO_EJECUTADO";
    test.provenance = "sin_evidencia";
    test.clasificacion = "El corte actual no contiene un caso ejecutable vinculado a este SEC.";
    continue;
  }
  test.estado = item.estado;
  test.provenance = "extraido";
  test.clasificacion = item.motivo;
  test.evidenceIds = ["EV-SEC-CURRENT-20261221"];
}
fs.writeFileSync(testsFile, `${JSON.stringify(tests, null, 2)}\n`);
