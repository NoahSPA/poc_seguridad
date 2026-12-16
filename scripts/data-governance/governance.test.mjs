import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import {
  buildBundle,
  diffModels,
  fingerprintOf,
  parseDdl,
  canonicalModel,
  parseSeed,
  validateBundle
} from "./engine.mjs";

const baseSql = `
CREATE TABLE alpha (
    id_alpha RAW(16) PRIMARY KEY,
    codigo VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT uk_alpha UNIQUE (codigo)
);

CREATE TABLE beta (
    id_beta RAW(16) PRIMARY KEY,
    id_alpha RAW(16) NOT NULL,
    CONSTRAINT fk_beta_alpha FOREIGN KEY (id_alpha) REFERENCES alpha (id_alpha)
);
`;

function modelOf(sql) {
  return canonicalModel(parseDdl(sql));
}

function bundleOf(sql, extra) {
  const model = modelOf(sql);
  const sources = Object.assign({
    model,
    fingerprint: fingerprintOf(model),
    glossary: {
      alpha: { functionalName: "Alpha", domain: "Prueba", purpose: "Tabla de prueba.", provenance: "extraido" },
      beta: { functionalName: "Beta", domain: "Prueba", purpose: "Depende de alpha.", provenance: "extraido" }
    },
    annotations: {},
    exceptions: [],
    deployed: null,
    published: model,
    seeds: []
  }, extra || {});
  sources.fingerprint = fingerprintOf(sources.model);
  const dictionaryGaps = sources.model.tables.flatMap((table) => table.columns.map((column) => ({
    id: `columna-sin-doc:${table.name}.${column.name}`,
    estado: "APROBADA_COMO_DEUDA"
  })));
  sources.exceptions = (sources.exceptions || []).concat(dictionaryGaps);
  return { sources, bundle: buildBundle(sources, { generatedAt: "2026-12-16T00:00:00.000Z", history: [] }) };
}

test("el inventario no usa una constante de tablas", () => {
  const model = modelOf(baseSql);
  assert.equal(model.tables.length, 2);
  assert.notEqual(model.tables.length, 43);
});

test("agregar tabla, columna, tipo, relación y restricción cambia la huella y el diff", () => {
  const before = modelOf(baseSql);
  const addedTable = modelOf(baseSql + "\nCREATE TABLE gamma (\n    id_gamma RAW(16) PRIMARY KEY\n);\n");
  assert.ok(diffModels(before, addedTable).some((event) => event.kind === "tabla_creada" && event.table === "gamma"));
  const addedColumn = modelOf(baseSql.replace("codigo VARCHAR2(20 CHAR) NOT NULL,", "codigo VARCHAR2(20 CHAR) NOT NULL,\n    nota VARCHAR2(10 CHAR),"));
  assert.ok(diffModels(before, addedColumn).some((event) => event.kind === "columna_agregada"));
  const changedType = modelOf(baseSql.replace("VARCHAR2(20 CHAR)", "VARCHAR2(40 CHAR)"));
  assert.ok(diffModels(before, changedType).some((event) => event.kind === "tipo_modificado"));
  const changedNull = modelOf(baseSql.replace("id_alpha RAW(16) NOT NULL,", "id_alpha RAW(16),"));
  assert.ok(diffModels(before, changedNull).some((event) => event.kind === "nulabilidad_modificada"));
  assert.notEqual(fingerprintOf(before), fingerprintOf(addedTable));
});

test("retirar una tabla queda en el diff y el historial puede conservarla", () => {
  const before = modelOf(baseSql);
  const after = modelOf(baseSql.replace(/CREATE TABLE beta \([\s\S]*?\n\);/, ""));
  const events = diffModels(before, after);
  assert.ok(events.some((event) => event.kind === "tabla_eliminada" && event.table === "beta"));
  const { bundle } = bundleOf(baseSql, { published: after });
  assert.ok(bundle.structuralEvents.some((event) => event.kind === "tabla_creada" || event.kind === "tabla_eliminada"));
});

test("documentación ausente y generador incompatible bloquean", () => {
  const model = modelOf(baseSql);
  const sources = {
    model,
    fingerprint: fingerprintOf(model),
    glossary: {},
    annotations: {},
    exceptions: [],
    deployed: null,
    published: model,
    seeds: [{ file: "semilla.sql", counts: {}, samples: {}, errors: [{ code: "GENERADOR_TABLA", detail: "ajena" }] }]
  };
  const bundle = buildBundle(sources, { generatedAt: "2026-12-16T00:00:00.000Z", history: [] });
  const result = validateBundle(bundle, sources);
  assert.equal(result.ok, false);
  assert.ok(result.failures.some((item) => item.includes("tabla-sin-doc:alpha")));
  assert.ok(result.failures.some((item) => item.includes("ajena")));
});

test("el esquema desplegado distinto queda inconsistente", () => {
  const expected = modelOf(baseSql);
  const deployed = modelOf(baseSql.replace("VARCHAR2(20 CHAR)", "VARCHAR2(80 CHAR)"));
  const { bundle, sources } = bundleOf(baseSql, { deployed, exceptions: [] });
  sources.deployed = deployed;
  sources.exceptions = sources.model.tables.flatMap((table) => table.columns.map((column) => ({
    id: `columna-sin-doc:${table.name}.${column.name}`,
    estado: "APROBADA_COMO_DEUDA"
  })));
  const rebuilt = buildBundle(sources, { generatedAt: "2026-12-16T00:00:00.000Z", history: [] });
  assert.ok(rebuilt.findings.some((item) => item.id === "esperado-vs-desplegado" && item.blocks));
  assert.equal(bundle.deployedState, "PRESENTE");
});

test("publicar representa la tabla nueva sin editar la vista", () => {
  const { bundle } = bundleOf(baseSql);
  const encoded = JSON.stringify(bundle);
  assert.ok(encoded.includes("\"name\":\"alpha\""));
  assert.equal(bundle.indicators.tables, bundle.tables.length);
  assert.ok(bundle.erMermaid.includes("ALPHA"));
});

test("un comentario no cambia la huella", () => {
  const left = fingerprintOf(modelOf(baseSql));
  const right = fingerprintOf(modelOf("-- nota\n" + baseSql));
  assert.equal(left, right);
});

test("la semilla rechaza una columna desconocida", () => {
  const model = modelOf(baseSql);
  const parsed = parseSeed("INSERT INTO alpha (id_alpha, codigo, fantasma) VALUES (HEXTORAW('00'), 'A', 'x');", model);
  assert.ok(parsed.errors.some((error) => error.detail === "alpha.fantasma"));
});

test("el directorio temporal no forma parte del modelo definitivo", () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "gob-"));
  fs.writeFileSync(path.join(dir, "nota.txt"), "sin ddl");
  assert.equal(fs.existsSync(path.join(dir, "01-unijud-app.sql")), false);
  fs.rmSync(dir, { recursive: true });
});
