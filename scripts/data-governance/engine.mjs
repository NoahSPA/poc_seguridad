import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";

const DOMAINS = [
  { id: "identidad", title: "Identidad y RBAC", tables: ["usuario", "rol", "permiso", "usuario_rol", "rol_permiso"] },
  { id: "organizacion", title: "Organización", tables: ["competencia", "tribunal", "tribunal_competencia", "usuario_tribunal", "grupo", "grupo_usuario", "ambito"] },
  { id: "judicial", title: "Dominio judicial", tables: ["causa", "causa_version", "tipo_causa", "estado_causa", "persona", "persona_version", "causa_persona", "causa_persona_version", "tipo_participacion", "documento", "documento_version"] },
  { id: "politicas", title: "Recursos y políticas", tables: ["recurso_protegido", "tipo_recurso", "clasificacion_seguridad", "politica_reserva", "politica_reserva_version", "politica_alcance", "regla_acceso", "regla_acceso_permiso", "regla_acceso_condicion"] },
  { id: "delegacion", title: "Administración y delegación", tables: ["autoridad_delegacion", "delegacion_permiso", "solicitud_seguridad", "solicitud_aprobacion", "politica_aprobacion"] },
  { id: "criptografia", title: "Protección criptográfica", tables: ["clave_referencia", "indice_ciego", "operacion_criptografica"] },
  { id: "auditoria", title: "Auditoría y consistencia", tables: ["security_revision", "historial_seguridad", "respaldo_recuperacion"] }
];

const SENSITIVE = /ciphertext|dek_|kek|hmac|motivo|rut|nombre|apellido|caratula|domicilio|email|telefono|payload|razon_social|nacimiento/i;

export function domainOf(table) {
  const found = DOMAINS.find((domain) => domain.tables.includes(table));
  return found ? found.id : "sin_dominio";
}

export function domainTitle(id) {
  return DOMAINS.find((domain) => domain.id === id)?.title || "Sin dominio asignado";
}

export function listDomains() {
  return DOMAINS.map((domain) => ({ id: domain.id, title: domain.title }));
}

function stripComments(sql) {
  return sql.replace(/--[^\n]*/g, "");
}

function splitTop(body) {
  const parts = [];
  let current = "";
  let depth = 0;
  let quote = false;
  for (let i = 0; i < body.length; i += 1) {
    const char = body[i];
    if (char === "'" && body[i - 1] !== "\\") quote = !quote;
    if (!quote && char === "(") depth += 1;
    if (!quote && char === ")") depth -= 1;
    if (!quote && depth === 0 && char === ",") {
      parts.push(current.trim());
      current = "";
      continue;
    }
    current += char;
  }
  if (current.trim()) parts.push(current.trim());
  return parts;
}

function parseType(raw) {
  const text = raw.replace(/\s+/g, " ").trim();
  const match = text.match(/^([A-Z0-9_]+)(?:\(([^)]*)\))?(?:\s+WITH\s+TIME\s+ZONE)?/i);
  const base = match ? match[1].toUpperCase() : text.toUpperCase();
  const args = match && match[2] ? match[2] : "";
  let length = null;
  let precision = null;
  let scale = null;
  if (/CHAR/i.test(args)) {
    const size = args.match(/(\d+)/);
    length = size ? Number(size[1]) : null;
  } else if (args.includes(",")) {
    const [left, right] = args.split(",");
    precision = Number(left);
    scale = Number(right);
  } else if (/^\d+$/.test(args.trim())) {
    if (base === "RAW" || base.startsWith("VARCHAR")) length = Number(args.trim());
    else precision = Number(args.trim());
  }
  const withZone = /WITH TIME ZONE/i.test(text);
  return {
    type: withZone ? `${base} WITH TIME ZONE` : base,
    length,
    precision,
    scale
  };
}

export function parseDdl(sql) {
  const clean = stripComments(sql);
  const tables = [];
  const tableRe = /CREATE TABLE\s+([a-z0-9_]+)\s*\(([\s\S]*?)\n\);/gi;
  let match;
  while ((match = tableRe.exec(clean))) {
    const name = match[1].toLowerCase();
    const columns = [];
    const constraints = [];
    for (const part of splitTop(match[2])) {
      const compact = part.replace(/\s+/g, " ").trim();
      const constraint = compact.match(/^CONSTRAINT\s+([a-z0-9_]+)\s+(.*)$/i);
      if (constraint) {
        constraints.push(readConstraint(constraint[1].toLowerCase(), constraint[2], name));
        continue;
      }
      const inlinePk = compact.match(/^([a-z0-9_]+)\s+(.+?)\s+PRIMARY KEY$/i);
      if (inlinePk) {
        const col = readColumn(inlinePk[1], inlinePk[2]);
        col.nullable = false;
        columns.push(col);
        constraints.push({ name: `pk_${name}`, kind: "P", columns: [col.name], reference: null, check: null });
        continue;
      }
      const colMatch = compact.match(/^([a-z0-9_]+)\s+(.+)$/i);
      if (colMatch) columns.push(readColumn(colMatch[1], colMatch[2]));
    }
    tables.push({ name, columns, constraints });
  }
  const indexes = [];
  const indexRe = /CREATE\s+(UNIQUE\s+)?INDEX\s+([a-z0-9_]+)\s+ON\s+([a-z0-9_]+)\s*\(([\s\S]*?)\)\s*;/gi;
  while ((match = indexRe.exec(clean))) {
    indexes.push({
      name: match[2].toLowerCase(),
      unique: Boolean(match[1]),
      table: match[3].toLowerCase(),
      expression: match[4].replace(/\s+/g, " ").trim()
    });
  }
  tables.sort((a, b) => a.name.localeCompare(b.name));
  indexes.sort((a, b) => a.name.localeCompare(b.name));
  return { tables, indexes };
}

function readColumn(name, rest) {
  const notNull = /\bNOT NULL\b/i.test(rest);
  const defaultMatch = rest.match(/\bDEFAULT\s+(.+?)(?:\s+NOT NULL|\s+NULL|$)/i);
  const typeSource = rest.replace(/\bNOT NULL\b/i, "").replace(/\bNULL\b/i, "").replace(/\bDEFAULT\s+.+$/i, "");
  const type = parseType(typeSource);
  return {
    name: name.toLowerCase(),
    type: type.type,
    length: type.length,
    precision: type.precision,
    scale: type.scale,
    nullable: !notNull,
    defaultValue: defaultMatch ? defaultMatch[1].trim() : null
  };
}

function readConstraint(name, rest, table) {
  const pk = rest.match(/^PRIMARY KEY\s*\(([^)]+)\)/i);
  if (pk) return { name, kind: "P", columns: cols(pk[1]), reference: null, check: null, table };
  const unique = rest.match(/^UNIQUE\s*\(([^)]+)\)/i);
  if (unique) return { name, kind: "U", columns: cols(unique[1]), reference: null, check: null, table };
  const fk = rest.match(/^FOREIGN KEY\s*\(([^)]+)\)\s+REFERENCES\s+([a-z0-9_]+)\s*\(([^)]+)\)/i);
  if (fk) {
    return {
      name,
      kind: "R",
      columns: cols(fk[1]),
      reference: { table: fk[2].toLowerCase(), columns: cols(fk[3]) },
      check: null,
      table
    };
  }
  const check = rest.match(/^CHECK\s*(\([\s\S]*\))$/i);
  return { name, kind: "C", columns: [], reference: null, check: check ? check[1].replace(/\s+/g, " ").trim() : rest, table };
}

function cols(text) {
  return text.split(",").map((item) => item.trim().toLowerCase()).filter(Boolean);
}

export function canonicalModel(parsed) {
  return {
    tables: parsed.tables.map((table) => ({
      name: table.name,
      columns: table.columns.map((column) => ({
        name: column.name,
        type: column.type,
        length: column.length,
        precision: column.precision,
        scale: column.scale,
        nullable: column.nullable,
        defaultValue: column.defaultValue
      })),
      constraints: table.constraints
        .map((item) => ({
          name: item.name,
          kind: item.kind,
          columns: item.columns,
          reference: item.reference,
          check: item.check
        }))
        .sort((a, b) => a.name.localeCompare(b.name))
    })),
    indexes: parsed.indexes.map((index) => ({
      name: index.name,
      unique: index.unique,
      table: index.table,
      expression: index.expression
    }))
  };
}

export function fingerprintOf(model) {
  return crypto.createHash("sha256").update(stable(model)).digest("hex");
}

function stable(value) {
  if (Array.isArray(value)) return `[${value.map(stable).join(",")}]`;
  if (value && typeof value === "object") {
    return `{${Object.keys(value).sort().map((key) => `${JSON.stringify(key)}:${stable(value[key])}`).join(",")}}`;
  }
  return JSON.stringify(value);
}

export function parseGlossaryMarkdown(markdown) {
  const entries = {};
  let domain = "sin_dominio";
  for (const line of markdown.split(/\r?\n/)) {
    const heading = line.match(/^###\s+\d+\.\s+(.+)/);
    if (heading) {
      domain = heading[1].replace(/\(\d+\)/, "").trim();
      continue;
    }
    const row = line.match(/^\|\s*([A-Z][A-Z0-9_]*)\s*\|\s*(.+)\|\s*$/);
    if (!row || row[1] === "TABLA" || row[1] === "REGLA") continue;
    entries[row[1].toLowerCase()] = {
      functionalName: row[1].replaceAll("_", " "),
      domain,
      purpose: row[2].replace(/\s+/g, " ").trim(),
      provenance: "extraido"
    };
  }
  return entries;
}

const SAFE_EXAMPLE = new Set(["codigo", "estado", "tipo", "nombre", "descripcion"]);

function readBalanced(sql, start) {
  if (sql[start] !== "(") return null;
  let depth = 0;
  let quote = false;
  for (let i = start; i < sql.length; i += 1) {
    const char = sql[i];
    if (char === "'") quote = !quote;
    if (!quote && char === "(") depth += 1;
    if (!quote && char === ")") {
      depth -= 1;
      if (depth === 0) return { text: sql.slice(start + 1, i), end: i + 1 };
    }
  }
  return null;
}

export function parseSeed(sql, model) {
  const known = new Map(model.tables.map((table) => [table.name, new Set(table.columns.map((column) => column.name))]));
  const counts = {};
  const samples = {};
  const errors = [];
  const insertRe = /INSERT INTO\s+([a-z0-9_]+)\s*\(([^)]+)\)\s*VALUES\s*/gi;
  let match;
  while ((match = insertRe.exec(sql))) {
    const table = match[1].toLowerCase();
    const names = cols(match[2]);
    if (!known.has(table)) {
      errors.push({ code: "GENERADOR_TABLA", detail: table });
      continue;
    }
    for (const name of names) {
      if (!known.get(table).has(name)) errors.push({ code: "GENERADOR_COLUMNA", detail: `${table}.${name}` });
    }
    counts[table] = (counts[table] || 0) + 1;
    const balanced = readBalanced(sql, match.index + match[0].length);
    if (!balanced) continue;
    const values = splitTop(balanced.text);
    const row = {};
    names.forEach((name, index) => {
      if (!SAFE_EXAMPLE.has(name)) return;
      const raw = (values[index] || "").trim();
      const text = raw.match(/^'([^']*)'$/);
      if (text && text[1].length <= 80 && !/clave|secret|password|token/i.test(text[1])) row[name] = text[1];
    });
    if (Object.keys(row).length) {
      samples[table] = samples[table] || [];
      if (samples[table].length < 8) samples[table].push(row);
    }
    insertRe.lastIndex = balanced.end;
  }
  return { counts, samples, errors };
}

export function diffModels(before, after) {
  const events = [];
  const left = new Map((before?.tables || []).map((table) => [table.name, table]));
  const right = new Map((after?.tables || []).map((table) => [table.name, table]));
  for (const name of right.keys()) {
    if (!left.has(name)) events.push({ kind: "tabla_creada", table: name });
  }
  for (const name of left.keys()) {
    if (!right.has(name)) events.push({ kind: "tabla_eliminada", table: name });
  }
  for (const [name, next] of right) {
    const prev = left.get(name);
    if (!prev) continue;
    const prevCols = new Map(prev.columns.map((column) => [column.name, column]));
    const nextCols = new Map(next.columns.map((column) => [column.name, column]));
    for (const [col, column] of nextCols) {
      if (!prevCols.has(col)) events.push({ kind: "columna_agregada", table: name, column: col });
      else {
        const old = prevCols.get(col);
        if (old.type !== column.type || old.length !== column.length || old.precision !== column.precision || old.scale !== column.scale) {
          events.push({ kind: "tipo_modificado", table: name, column: col, from: old.type, to: column.type });
        }
        if (old.nullable !== column.nullable) events.push({ kind: "nulabilidad_modificada", table: name, column: col });
        if (old.defaultValue !== column.defaultValue) events.push({ kind: "default_modificado", table: name, column: col });
      }
    }
    for (const col of prevCols.keys()) {
      if (!nextCols.has(col)) events.push({ kind: "columna_eliminada", table: name, column: col });
    }
    const prevKeys = new Set(prev.constraints.map((item) => `${item.kind}:${item.name}`));
    const nextKeys = new Set(next.constraints.map((item) => `${item.kind}:${item.name}`));
    for (const key of nextKeys) if (!prevKeys.has(key)) events.push({ kind: "restriccion_creada", table: name, constraint: key });
    for (const key of prevKeys) if (!nextKeys.has(key)) events.push({ kind: "restriccion_eliminada", table: name, constraint: key });
  }
  return events.sort((a, b) => JSON.stringify(a).localeCompare(JSON.stringify(b)));
}

function readJson(file, fallback) {
  if (!file || !fs.existsSync(file)) return fallback;
  return JSON.parse(fs.readFileSync(file, "utf8"));
}

export function loadSources(options) {
  const ddl = fs.readFileSync(options.ddlPath, "utf8");
  const parsed = parseDdl(ddl);
  const model = canonicalModel(parsed);
  const fingerprint = fingerprintOf(model);
  const glossary = options.glossaryPath && fs.existsSync(options.glossaryPath)
    ? parseGlossaryMarkdown(fs.readFileSync(options.glossaryPath, "utf8"))
    : {};
  const annotations = readJson(options.annotationsPath, {});
  const exceptions = readJson(options.exceptionsPath, []);
  const deployed = readJson(options.deployedPath, null);
  const published = readJson(options.publishedModelPath, null);
  const seeds = [];
  for (const file of options.seedPaths || []) {
    if (fs.existsSync(file)) seeds.push({ file, ...parseSeed(fs.readFileSync(file, "utf8"), model) });
  }
  return { parsed, model, fingerprint, glossary, annotations, exceptions, deployed, published, seeds };
}

function columnDoc(table, column, glossary, annotations) {
  const note = annotations[table]?.columns?.[column];
  if (note?.description) return { description: note.description, provenance: "declarado", sensitivity: note.sensitivity || null, encryption: note.encryption || null, example: note.example || null };
  return {
    description: null,
    provenance: "pendiente_validacion",
    sensitivity: SENSITIVE.test(column) ? "RESERVADO" : "INTERNO",
    encryption: SENSITIVE.test(column) ? "no exponer; cifrado según diseño si el dato es reservado" : "no aplica al metadato",
    example: null
  };
}

export function buildBundle(sources, meta) {
  const counts = {};
  const samples = {};
  const generatorErrors = [];
  for (const seed of sources.seeds) {
    generatorErrors.push(...seed.errors.map((error) => ({ ...error, file: path.basename(seed.file) })));
    for (const [table, count] of Object.entries(seed.counts)) counts[table] = (counts[table] || 0) + count;
    for (const [table, rows] of Object.entries(seed.samples)) samples[table] = rows;
  }
  const documentedNames = new Set(Object.keys(sources.glossary));
  const tables = sources.model.tables.map((table) => {
    const note = sources.annotations[table.name] || {};
    const fromDoc = sources.glossary[table.name];
    const relations = table.constraints.filter((item) => item.kind === "R").map((item) => ({
      name: item.name,
      kind: "fisica",
      from: table.name,
      columns: item.columns,
      to: item.reference.table,
      toColumns: item.reference.columns
    }));
    for (const logical of note.logicalRelations || []) {
      relations.push({ name: logical.name, kind: "logica", from: table.name, columns: logical.columns || [], to: logical.to, toColumns: logical.toColumns || [] });
    }
    return {
      name: table.name,
      functionalName: note.functionalName || fromDoc?.functionalName || table.name,
      domain: note.domain || (fromDoc ? fromDoc.domain : domainTitle(domainOf(table.name))),
      domainId: domainOf(table.name),
      purpose: note.purpose || fromDoc?.purpose || null,
      purposeProvenance: note.purpose ? "declarado" : fromDoc ? "extraido" : "sin_evidencia",
      responsibility: note.responsibility || "Responsabilidad de la tabla según el dominio documentado en el diseño físico.",
      justification: note.justification || fromDoc?.purpose || null,
      businessRules: note.businessRules || table.constraints.filter((item) => item.kind === "C").map((item) => item.check),
      services: note.services || [],
      lifecycle: note.lifecycle || "Vigencia y cierre según columnas de estado o intervalo, cuando existen.",
      sensitivity: note.sensitivity || (table.columns.some((column) => SENSITIVE.test(column.name)) ? "RESERVADO" : "INTERNO"),
      security: note.security || ["Deny by default en la aplicación", "Sin secretos en el catálogo publicado"],
      relations,
      syntheticCount: counts[table.name] || 0,
      samples: samples[table.name] || [],
      tests: note.tests || [],
      decisions: note.decisions || [],
      emptyJustification: note.emptyJustification || null
    };
  });
  const dictionary = [];
  for (const table of sources.model.tables) {
    const keys = new Map();
    for (const constraint of table.constraints) {
      for (const column of constraint.columns) {
        const current = keys.get(column) || [];
        current.push({ name: constraint.name, kind: constraint.kind, reference: constraint.reference });
        keys.set(column, current);
      }
    }
    for (const column of table.columns) {
      const doc = columnDoc(table.name, column.name, sources.glossary, sources.annotations);
      dictionary.push({
        table: table.name,
        column: column.name,
        type: column.type,
        length: column.length,
        precision: column.precision,
        scale: column.scale,
        nullable: column.nullable,
        defaultValue: column.defaultValue,
        keys: keys.get(column.name) || [],
        description: doc.description,
        descriptionProvenance: doc.provenance,
        sensitivity: doc.sensitivity,
        encryption: doc.encryption,
        example: doc.example,
        structuralProvenance: "extraido"
      });
    }
  }
  const relations = tables.flatMap((table) => table.relations);
  const approved = new Set((sources.exceptions || []).filter((item) => item.estado === "APROBADA_COMO_DEUDA" || item.estado === "APROBADA").map((item) => item.id));
  const findings = qualityFindings({ tables, dictionary, relations, sources, generatorErrors, approved, counts });
  const history = Array.isArray(meta.history) ? meta.history : [];
  const structuralEvents = diffModels(sources.published, sources.model);
  const fingerprint = fingerprintOf(sources.model);
  const deployedFingerprint = sources.deployed ? fingerprintOf(sources.deployed) : null;
  const sync = syncState({ findings });
  const documentedColumns = dictionary.filter((item) => item.description).length;
  const tablesWithPurpose = tables.filter((item) => item.purpose).length;
  const tablesWithRows = tables.filter((item) => item.syntheticCount > 0 || item.emptyJustification).length;
  const indicators = {
    tables: tables.length,
    columns: dictionary.length,
    domains: new Set(tables.map((item) => item.domainId)).size,
    physicalRelations: relations.filter((item) => item.kind === "fisica").length,
    logicalRelations: relations.filter((item) => item.kind === "logica").length,
    integrityConstraints: sources.model.tables.reduce((sum, table) => sum + table.constraints.length, 0),
    syntheticRows: Object.values(counts).reduce((sum, value) => sum + value, 0),
    documentationCoverage: ratio(tablesWithPurpose, tables.length),
    columnDocumentationCoverage: ratio(documentedColumns, dictionary.length),
    syntheticCoverage: ratio(tablesWithRows, tables.length),
    testCoverage: ratio(tables.filter((item) => item.tests.length).length, tables.length),
    sync: sync.code,
    schemaRevision: meta.schemaRevision || null,
    lastVerification: meta.verifiedAt || null,
    fingerprint,
    deployedFingerprint,
    publishedFingerprint: sources.published ? fingerprintOf(sources.published) : null,
    maturity: maturity(tablesWithPurpose, tables.length, documentedColumns, dictionary.length, findings)
  };
  return {
    meta: {
      kind: "instantanea",
      generatedAt: meta.generatedAt,
      fingerprint,
      revision: meta.revision || null,
      oracleConsulted: false,
      note: "Instantánea publicada. No es una consulta en tiempo real a Oracle."
    },
    indicators,
    domains: listDomains(),
    tables,
    dictionary,
    relations,
    erMermaid: toMermaid(relations),
    samples,
    history,
    structuralEvents,
    findings,
    generatorErrors,
    deployedState: deployedFingerprint ? "PRESENTE" : "NO_VERIFICADO"
  };
}

function ratio(part, total) {
  if (!total) return 0;
  return Math.round((part / total) * 1000) / 10;
}

function maturity(tablesOk, tables, columnsOk, columns, findings) {
  const blocking = findings.filter((item) => item.blocks).length;
  if (blocking) return { level: 1, name: "Diseñado con brechas", blocks: blocking };
  const score = (tablesOk / tables) * 0.4 + (columnsOk / Math.max(columns, 1)) * 0.2 + 0.4;
  if (score >= 0.9 && columnsOk === columns) return { level: 3, name: "Documentado", blocks: 0 };
  return { level: 2, name: "Inventariado", blocks: 0 };
}

function qualityFindings({ tables, dictionary, relations, sources, generatorErrors, approved, counts }) {
  const findings = [];
  const push = (id, estado, detail, blocks) => findings.push({ id, estado, detail, blocks: blocks && !approved.has(id) });
  for (const table of tables) {
    if (!table.purpose) push(`tabla-sin-doc:${table.name}`, "PENDIENTE_REVISION", table.name, true);
    if (!table.syntheticCount && !table.emptyJustification) {
      push(`sinteticos:${table.name}`, "PENDIENTE_REVISION", table.name, false);
    }
  }
  for (const column of dictionary) {
    if (!column.description) push(`columna-sin-doc:${column.table}.${column.column}`, "PENDIENTE_REVISION", `${column.table}.${column.column}`, true);
  }
  for (const table of sources.model.tables) {
    for (const constraint of table.constraints.filter((item) => item.kind === "R")) {
      const present = relations.some((item) => item.kind === "fisica" && item.name === constraint.name);
      if (!present) push(`relacion-omitida:${constraint.name}`, "INCONSISTENTE", constraint.name, true);
    }
  }
  const docOnly = [...Object.keys(sources.glossary)].filter((name) => !tables.some((table) => table.name === name));
  for (const name of docOnly) push(`doc-sin-ddl:${name}`, "PENDIENTE_REVISION", name, false);
  for (const error of generatorErrors) push(`generador:${error.detail}`, "INCONSISTENTE", `${error.file} ${error.detail}`, true);
  if (sources.published && fingerprintOf(sources.published) !== fingerprintOf(sources.model)) {
    push("publicado-distinto", "DESACTUALIZADO", "La instantánea publicada no coincide con el DDL esperado.", true);
  }
  if (!sources.deployed) push("desplegado-no-verificado", "NO_VERIFICADO", "No hay metadatos Oracle de solo lectura en esta ejecución.", false);
  else if (fingerprintOf(sources.deployed) !== fingerprintOf(sources.model)) {
    push("esperado-vs-desplegado", "INCONSISTENTE", "El modelo desplegado difiere del DDL versionado.", true);
  }
  if (!counts || Object.keys(counts).length === 0) push("semilla-no-leida", "NO_VERIFICADO", "No se leyeron INSERT de semillas.", false);
  const testsLinked = tables.some((table) => table.tests.length);
  if (!testsLinked) push("pruebas-sin-vinculo", "NO_VERIFICADO", "Ninguna tabla declara pruebas asociadas.", false);
  return findings;
}

function syncState({ findings }) {
  if (findings.some((item) => item.blocks && item.estado === "INCONSISTENTE")) return { code: "INCONSISTENTE" };
  if (findings.some((item) => item.blocks && item.estado === "DESACTUALIZADO")) return { code: "DESACTUALIZADO" };
  if (findings.some((item) => item.blocks)) return { code: "PENDIENTE_REVISION" };
  return { code: "SINCRONIZADO" };
}

export function toMermaid(relations) {
  const lines = ["erDiagram"];
  for (const relation of relations.filter((item) => item.kind === "fisica")) {
    lines.push(`  ${relation.from.toUpperCase()} }o--|| ${relation.to.toUpperCase()} : ${relation.name}`);
  }
  return lines.join("\n");
}

export function validateBundle(bundle, sources) {
  const failures = [];
  if (bundle.meta.fingerprint !== fingerprintOf(sources.model)) failures.push("La huella del paquete no coincide con el modelo esperado.");
  if (sources.published && fingerprintOf(sources.published) !== fingerprintOf(sources.model)) {
    failures.push("El modelo publicado está desactualizado respecto del DDL.");
  }
  for (const finding of bundle.findings) {
    if (finding.blocks) failures.push(`${finding.id}: ${finding.detail}`);
  }
  const orphanSeeds = bundle.generatorErrors.length;
  if (orphanSeeds) failures.push(`Generadores incompatibles: ${orphanSeeds}`);
  return { ok: failures.length === 0, failures: [...new Set(failures)] };
}

export function columnBaselineExceptions(dictionary) {
  return dictionary.filter((item) => !item.description).map((item) => ({
    id: `columna-sin-doc:${item.table}.${item.column}`,
    estado: "APROBADA_COMO_DEUDA",
    motivo: "La línea base documenta la tabla en el diseño físico. La descripción de esta columna queda pendiente de revisión humana.",
    alcance: `${item.table}.${item.column}`
  }));
}
