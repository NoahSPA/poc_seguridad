const PROVENANCE = new Set([
  "extraido",
  "declarado",
  "inferido",
  "pendiente_validacion",
  "sin_evidencia"
]);

const USABLE = new Set(["extraido", "declarado"]);
const USE_CASE_STATUS = new Set([
  "PENDIENTE",
  "EN PROGRESO",
  "IMPLEMENTADO",
  "VERIFICADO",
  "BLOQUEADO",
  "NO APLICABLE"
]);

const LEVELS = [
  { level: 0, name: "Inexistente" },
  { level: 1, name: "Diseñado" },
  { level: 2, name: "Implementado" },
  { level: 3, name: "Verificado" },
  { level: 4, name: "Medido" },
  { level: 5, name: "Operable" }
];

const THREAT_IMPACT = {
  "Causa reservada": { value: 5, reason: "Dato reservado." },
  "Contenido reservado": { value: 5, reason: "Dato reservado." },
  Grant: { value: 5, reason: "Permiso sobre un dato reservado." },
  "Sesión": { value: 4, reason: "Identidad de la sesión." },
  "Bitácora": { value: 4, reason: "Evidencia de acceso." },
  "Fixture y bitácora": { value: 4, reason: "Fixture protegido o evidencia." },
  "DTO y logs": { value: 4, reason: "Dato sensible en una salida." },
  Build: { value: 4, reason: "Artefacto que se ejecuta." },
  "Solicitud": { value: 3, reason: "Operación que el servidor puede rechazar." },
  "Disponibilidad del control": { value: 3, reason: "Indisponibilidad con fallo cerrado." }
};

const IMPACT_LEVEL = {
  5: "Dato reservado o permiso sobre ese dato.",
  4: "Identidad, evidencia, salida sensible o artefacto.",
  3: "Operación rechazable o indisponibilidad con fallo cerrado."
};

const THREAT_BANDS = [
  { name: "bajo", max: 4 },
  { name: "medio", max: 9 },
  { name: "alto", max: 15 },
  { name: "crítico", max: 25 }
];

function controlsForThreat(threat, controls) {
  const ids = new Set(threat.controlIds || []);
  for (const control of controls.values()) {
    if ((control.threatIds || []).includes(threat.id)) ids.add(control.id);
  }
  return [...ids].map((id) => controls.get(id));
}

function threatProbability(threat, controls, tests) {
  if (threat.confirmedVulnerability) return { value: 5, reason: "La ficha marca una vulnerabilidad confirmada." };
  const linkedControls = controlsForThreat(threat, controls);
  if (linkedControls.some((item) => !item)) return { value: 4, reason: "Falta un control citado en el catálogo." };
  const linkedTests = [];
  for (const control of linkedControls) {
    for (const id of control.testIds || []) linkedTests.push(tests.get(id) || { id, estado: "AUSENTE" });
  }
  const failed = linkedTests.find((item) => item.estado === "FALLIDO");
  if (failed) return { value: 5, reason: `${failed.id} está fallida.` };
  const open = linkedTests.find((item) => item.estado === "NO_EJECUTADO" || item.estado === "PARCIAL" || item.estado === "AUSENTE");
  if (open) return { value: 4, reason: `${open.id} no está verificada.` };
  const untested = linkedControls.find((item) => !(item.testIds || []).length);
  if (untested) return { value: 4, reason: `${untested.id} no tiene pruebas.` };
  const pending = linkedControls.find((item) => item.estado !== "VERIFICADO");
  if (pending) return { value: 3, reason: `${pending.id} sigue ${pending.estado} y sus pruebas están verificadas.` };
  if (threat.estado === "mitigada en el corte") return { value: 1, reason: "Controles y pruebas verificados, y el corte marca la amenaza mitigada." };
  return { value: 2, reason: "Controles y pruebas verificados. Queda el residual declarado." };
}

function threatCoverageStatus(threat, probability) {
  if (probability.value === 5) return "NO CUMPLE";
  if (threat.estado === "mitigada en el corte" && probability.value === 1) return "CUMPLE EN POC";
  return "PARCIAL";
}

export function scoreThreats(catalog) {
  const controls = byId(catalog.controls, "control");
  const tests = byId(catalog.tests, "prueba");
  const items = catalog.threats.map((threat) => {
    const impact = THREAT_IMPACT[threat.asset];
    if (!impact) throw new Error(`Activo sin impacto en la regla: ${threat.id} ${threat.asset}`);
    const probability = threatProbability(threat, controls, tests);
    const coverageStatus = threatCoverageStatus(threat, probability);
    const product = probability.value * impact.value;
    const band = THREAT_BANDS.find((item) => product <= item.max);
    if (!band) throw new Error(`Producto fuera de banda: ${threat.id} ${product}`);
    return {
      id: threat.id,
      probability: probability.value,
      probabilityReason: probability.reason,
      impact: impact.value,
      impactReason: impact.reason,
      product,
      band: band.name
      ,coverageStatus
      ,gap: threat.nextAction ? `${threat.residual || "Brecha declarada."} Acción: ${threat.nextAction}` : (threat.residual || "Sin brecha declarada; requiere revisión humana y evidencia del corte.")
    };
  });
  return {
    provenance: "regla",
    note: "Colocación del catálogo. Usa los controles citados por la amenaza y los que la citan. No es frecuencia observada ni daño institucional.",
    probability: [
      { value: 5, text: "Vulnerabilidad confirmada o prueba fallida." },
      { value: 4, text: "Prueba no verificada, prueba ausente o control sin pruebas." },
      { value: 3, text: "Pruebas verificadas y algún control todavía abierto." },
      { value: 2, text: "Controles y pruebas verificados, con residual declarado." },
      { value: 1, text: "Controles y pruebas verificados, y la amenaza está mitigada en el corte." }
    ],
    impact: [5, 4, 3].map((value) => ({
      value,
      assets: Object.entries(THREAT_IMPACT).filter((entry) => entry[1].value === value).map((entry) => entry[0]),
      text: IMPACT_LEVEL[value]
    })),
    bands: THREAT_BANDS.map((item) => ({ name: item.name, max: item.max })),
    items
  };
}

function byId(items, label) {
  const map = new Map();
  for (const item of items || []) {
    if (!item || typeof item.id !== "string" || map.has(item.id)) {
      throw new Error(`Identificador duplicado o ausente en ${label}: ${item && item.id}`);
    }
    if (!PROVENANCE.has(item.provenance)) {
      throw new Error(`${label} ${item.id} no declara procedencia válida`);
    }
    map.set(item.id, item);
  }
  return map;
}

function criterionResult(result, detail) {
  return { result, detail };
}

export function evaluateRule(rule, catalog, indexes) {
  switch (rule.kind) {
    case "everyUseCaseVerified": {
      const scope = rule.ids?.length
        ? rule.ids.map((id) => indexes.useCases.get(id) || { id, estado: "AUSENTE", provenance: "ausente", obligatorio: true })
        : catalog.useCases;
      const na = scope.filter((item) => item.estado === "NO APLICABLE" && item.obligatorio);
      if (na.length) {
        return criterionResult("FAIL", `Caso obligatorio declarado no aplicable: ${na.map((item) => item.id).join(", ")}`);
      }
      if (!scope.length) return criterionResult("MISSING", "No hay casos de uso en el catálogo.");
      const pending = scope.filter((item) => item.estado !== "VERIFICADO" || !USABLE.has(item.provenance));
      if (pending.length) {
        return criterionResult(
          "FAIL",
          `Sin verificación utilizable: ${pending.map((item) => `${item.id} ${item.estado} ${item.provenance}`).join("; ")}`
        );
      }
      return criterionResult("PASS", `${scope.length} de ${scope.length} casos verificados.`);
    }
    case "testsVerified": {
      const missing = [];
      const failed = [];
      for (const id of rule.ids) {
        const test = indexes.tests.get(id);
        if (!test) missing.push(id);
        else if (test.estado === "FALLIDO") failed.push(id);
        else if (test.estado !== "VERIFICADO") missing.push(`${id} ${test.estado}`);
        else if (!USABLE.has(test.provenance)) missing.push(`${id} procedencia ${test.provenance}`);
        else if (!test.evidenceIds || !test.evidenceIds.length) missing.push(`${id} sin evidencia utilizable`);
      }
      if (failed.length) return criterionResult("FAIL", `Pruebas fallidas: ${failed.join(", ")}`);
      if (missing.length) return criterionResult("MISSING", `Sin verificación utilizable: ${missing.join(", ")}`);
      return criterionResult("PASS", `${rule.ids.length} pruebas verificadas con evidencia utilizable.`);
    }
    case "measurementPresent": {
      const missing = [];
      for (const id of rule.ids) {
        const measurement = indexes.measurements.get(id);
        if (!measurement || !USABLE.has(measurement.provenance)) missing.push(id);
      }
      if (missing.length) return criterionResult("MISSING", `Sin medición utilizable: ${missing.join(", ")}`);
      return criterionResult("PASS", rule.ids.join(", "));
    }
    case "asvsExactClosed": {
      const exact = catalog.requirements.filter((item) => item.identifierPrecision === "exacto");
      if (!exact.length) return criterionResult("MISSING", "No hay requisitos con identificador exacto.");
      const failed = exact.filter((item) => item.resultado === "no-cumple");
      const open = exact.filter((item) => item.resultado === "no-evaluado" || item.resultado === "parcial");
      if (failed.length) return criterionResult("FAIL", `No cumple: ${failed.map((item) => item.id).join(", ")}`);
      if (open.length) return criterionResult("MISSING", `${open.length} de ${exact.length} requisitos exactos siguen abiertos.`);
      return criterionResult("PASS", `${exact.length} requisitos exactos cerrados.`);
    }
    case "evidencePresent": {
      const missing = rule.ids.filter((id) => !indexes.evidence.get(id));
      if (missing.length) return criterionResult("MISSING", `Sin registro: ${missing.join(", ")}`);
      return criterionResult("PASS", rule.ids.join(", "));
    }
    case "measurementThreshold": {
      const measurement = indexes.measurements.get(rule.measurementId);
      if (!measurement) return criterionResult("MISSING", `Medición ${rule.measurementId} ausente.`);
      if (!USABLE.has(measurement.provenance)) {
        return criterionResult("MISSING", `${rule.measurementId} es ${measurement.provenance} y no puede aprobar un umbral.`);
      }
      if (measurement.metric !== rule.metric) {
        return criterionResult("MISSING", `Métrica distinta: ${measurement.metric}.`);
      }
      const ok = rule.operator === "<=" ? measurement.value <= rule.threshold : measurement.value === rule.threshold;
      return ok
        ? criterionResult("PASS", `${measurement.value} ${measurement.unit} ${rule.operator} ${rule.threshold}.`)
        : criterionResult("FAIL", `${measurement.value} ${measurement.unit} no cumple ${rule.operator} ${rule.threshold}.`);
    }
    case "fact": {
      const fact = indexes.facts.get(rule.fact);
      if (!fact) return criterionResult("MISSING", `Hecho ${rule.fact} no registrado.`);
      if (!USABLE.has(fact.provenance)) {
        return criterionResult("MISSING", `${rule.fact} tiene procedencia ${fact.provenance}.`);
      }
      if (fact.value === true && rule.expect === true) return criterionResult("PASS", fact.detail || rule.fact);
      if (fact.value === false && rule.expect === true) return criterionResult("FAIL", fact.detail || `${rule.fact} es falso.`);
      if (fact.value == null) return criterionResult("MISSING", fact.detail || rule.fact);
      return criterionResult("FAIL", fact.detail || `${rule.fact} no coincide.`);
    }
    case "factPresent": {
      const fact = indexes.facts.get(rule.fact);
      if (!fact || fact.value !== true || !USABLE.has(fact.provenance)) {
        return criterionResult("MISSING", fact && fact.detail ? fact.detail : `Sin evidencia utilizable de ${rule.fact}.`);
      }
      return criterionResult("PASS", fact.detail || rule.fact);
    }
    case "supplyChainGate": {
      const report = catalog.supplyScope?.result;
      if (!report || !["APROBADO", "FALLIDO"].includes(report.status)) {
        return criterionResult("MISSING", "Falta el resultado del evaluador de G5.");
      }
      if (report.status === "FALLIDO") return criterionResult("FAIL", report.errors.join(" "));
      if (!report.scopeEvidenceValid || report.blocking.length || report.pending.length || report.errors.length) {
        return criterionResult("FAIL", "El resultado del evaluador no concuerda con su evidencia o clasificación.");
      }
      return criterionResult("PASS", `Aislamiento evaluado. ${report.auxiliary.length} hallazgos auxiliares y ${report.residual.length} residuales.`);
    }
    case "componentsImplemented": {
      const bad = [];
      for (const id of rule.ids) {
        const component = indexes.components.get(id);
        if (!component) bad.push(`${id} ausente`);
        else if (!component.implemented) bad.push(`${id} sin implementación identificada`);
        else if (!USABLE.has(component.provenance)) bad.push(`${id} procedencia ${component.provenance}`);
      }
      if (bad.length) return criterionResult("FAIL", bad.join("; "));
      return criterionResult("PASS", `Implementación identificada: ${rule.ids.join(", ")}.`);
    }
    case "humanAcceptance": {
      const fact = indexes.facts.get("humanAcceptance");
      if (!fact || fact.value !== true) {
        return criterionResult("MISSING", "No hay aceptación humana registrada.");
      }
      return criterionResult("PASS", "Aceptación humana registrada.");
    }
    default:
      return criterionResult("MISSING", `Regla desconocida ${rule.kind}. El motor no la interpreta como aprobación.`);
  }
}

function expandCriterion(criterion, catalog, indexes) {
  if (criterion.kind !== "everyUseCaseVerified") {
    return [{ ...criterion, ...evaluateRule(criterion, catalog, indexes) }];
  }
  return catalog.useCases.map((useCase) => {
    const verified = useCase.estado === "VERIFICADO" && USABLE.has(useCase.provenance);
    const obligatorioNoAplicable = useCase.estado === "NO APLICABLE" && useCase.obligatorio;
    return {
      id: useCase.id,
      kind: criterion.kind,
      mandatory: Boolean(useCase.obligatorio),
      text: `${useCase.id} ${useCase.nombre}`,
      ...criterionResult(
        verified && !obligatorioNoAplicable ? "PASS" : "FAIL",
        obligatorioNoAplicable ? "Obligatorio declarado no aplicable" : useCase.estado
      )
    };
  });
}

function gateStatus(results) {
  const fullCatalog = results.some((item) => item.kind === "everyUseCaseVerified");
  if (fullCatalog && results.some((item) => item.result === "FAIL")) return "FALLIDO";
  if (fullCatalog && results.some((item) => item.result === "BLOCKED")) return "BLOQUEADO";
  if (fullCatalog && results.some((item) => item.result === "MISSING")) return "NO EVALUADO";
  const mandatory = results.filter((item) => item.mandatory);
  if (mandatory.some((item) => item.result === "FAIL")) return "FALLIDO";
  if (mandatory.some((item) => item.result === "BLOCKED")) return "BLOQUEADO";
  if (mandatory.some((item) => item.result === "MISSING")) return "NO EVALUADO";
  if (mandatory.length && mandatory.every((item) => item.result === "PASS")) return "APROBADO";
  return "NO EVALUADO";
}

function relationTargets(item, field, index, issues, owner) {
  for (const id of item[field] || []) {
    if (!index.get(id)) issues.push({ kind: "referencia", owner, field, id, provenance: "inferido" });
  }
}

function maturityFor(dimension, catalog, indexes) {
  const achieved = [];
  const blocked = [];
  let level = 0;
  const ordered = [...dimension.rules].sort((a, b) => a.level - b.level);
  for (const rule of ordered) {
    if (rule.level !== level + 1) {
      blocked.push({ level: rule.level, detail: "El nivel no es consecutivo y no se evalúa." });
      break;
    }
    const outcome = evaluateRule(rule, catalog, indexes);
    if (outcome.result !== "PASS") {
      blocked.push({ level: rule.level, detail: outcome.detail, result: outcome.result });
      break;
    }
    level = rule.level;
    achieved.push({ level, detail: outcome.detail });
  }
  const meta = LEVELS.find((item) => item.level === level);
  return {
    id: dimension.id,
    name: dimension.name,
    critical: Boolean(dimension.critical),
    pillarId: dimension.pillarId || null,
    target: dimension.target,
    level,
    nameAtLevel: meta.name,
    gap: Math.max(dimension.target - level, 0),
    achieved,
    next: blocked[0] || null,
    justification: achieved.length
      ? achieved.map((item) => `Nivel ${item.level}: ${item.detail}`).join(" ")
      : "No hay evidencia utilizable para el nivel 1.",
    limitation: dimension.limitation || "La evidencia histórica no está ligada a un commit: el árbol no es un repositorio Git.",
    humanValidation: "pendiente",
    provenance: "inferido"
  };
}

export function evaluate(catalog, options = {}) {
  const useCases = catalog.useCases || [];
  for (const item of useCases) {
    if (!USE_CASE_STATUS.has(item.estado)) throw new Error(`Estado de caso no permitido: ${item.id}`);
    if (item.obligatorio && item.estado === "NO APLICABLE") {
      throw new Error(`${item.id} es obligatorio y no puede quedar no aplicable.`);
    }
  }

  const indexes = {
    components: byId(catalog.components, "componente"),
    useCases: byId(useCases, "caso"),
    pillars: byId(catalog.pillars, "pilar"),
    controls: byId(catalog.controls, "control"),
    tests: byId(catalog.tests, "prueba"),
    evidence: byId(catalog.evidence, "evidencia"),
    threats: byId(catalog.threats, "amenaza"),
    requirements: byId(catalog.requirements, "requisito"),
    decisions: byId(catalog.decisions, "decisión"),
    endpoints: byId(catalog.endpoints, "endpoint"),
    events: byId(catalog.auditEvents, "evento"),
    dependencies: byId(catalog.dependencies, "dependencia"),
    measurements: byId(catalog.measurements, "medición"),
    flows: byId(catalog.flows, "flujo"),
    facts: byId(catalog.facts, "hecho"),
    bases: byId(catalog.bases, "base"),
    guides: byId(catalog.guides || [], "guía")
  };

  const issues = [];
  const lists = [
    ["components", indexes.components],
    ["useCases", indexes.useCases],
    ["controls", indexes.controls],
    ["tests", indexes.tests],
    ["threats", indexes.threats],
    ["requirements", indexes.requirements],
    ["endpoints", indexes.endpoints],
    ["flows", indexes.flows]
  ];
  const fields = {
    components: ["controlIds", "threatIds", "useCaseIds", "testIds", "decisionIds"],
    useCases: ["controlIds", "testIds", "componentIds", "endpointIds", "threatIds", "pillarIds"],
    controls: ["testIds", "evidenceIds", "requirementIds", "componentIds", "threatIds"],
    tests: ["evidenceIds", "controlIds", "useCaseIds", "pillarIds"],
    threats: ["controlIds"],
    requirements: ["controlIds"],
    endpoints: ["useCaseIds", "testIds"],
    flows: ["evidenceIds", "componentIds"]
  };
  const indexByField = {
    controlIds: indexes.controls,
    threatIds: indexes.threats,
    useCaseIds: indexes.useCases,
    testIds: indexes.tests,
    decisionIds: indexes.decisions,
    componentIds: indexes.components,
    endpointIds: indexes.endpoints,
    pillarIds: indexes.pillars,
    evidenceIds: indexes.evidence,
    requirementIds: indexes.requirements
  };
  for (const [name] of lists) {
    for (const item of catalog[name] || []) {
      for (const field of fields[name] || []) {
        relationTargets(item, field, indexByField[field], issues, `${name}:${item.id}`);
      }
    }
  }

  for (const relation of catalog.relationships || []) {
    if (!indexes.components.get(relation.from) || !indexes.components.get(relation.to)) {
      issues.push({ kind: "relacion", owner: relation.id, provenance: "inferido" });
    }
  }

  for (const test of catalog.tests) {
    if (test.estado === "VERIFICADO" && (!test.evidenceIds || !test.evidenceIds.length)) {
      issues.push({ kind: "verificado-sin-evidencia", owner: test.id, provenance: "inferido" });
    }
  }

  const orphans = catalog.controls
    .filter((item) => !(item.testIds || []).length || !(item.evidenceIds || []).length)
    .map((item) => item.id);

  const gateResults = (catalog.gates || []).map((gate) => {
    const criteria = gate.criteria.flatMap((criterion) => expandCriterion(criterion, catalog, indexes));
    return {
      id: gate.id,
      name: gate.name,
      planStatus: gate.planStatus,
      planSource: gate.planSource,
      calculatedStatus: gateStatus(criteria),
      criteria,
      provenance: "inferido"
    };
  });

  const maturity = (catalog.maturity.dimensions || []).map((dimension) => maturityFor(dimension, catalog, indexes));
  const critical = maturity.filter((item) => item.critical);
  const criticalMin = critical.reduce((min, item) => Math.min(min, item.level), 5);

  const testTally = { VERIFICADO: 0, FALLIDO: 0, OMITIDO: 0, "NO APLICABLE": 0, NO_EJECUTADO: 0, PARCIAL: 0, IMPLEMENTADO: 0 };
  for (const test of catalog.tests) {
    if (!(test.estado in testTally)) throw new Error(`Resultado de prueba no contemplado: ${test.id}`);
    testTally[test.estado] += 1;
  }

  const useCaseTally = {};
  for (const status of USE_CASE_STATUS) useCaseTally[status] = 0;
  for (const item of useCases) useCaseTally[item.estado] += 1;

  const requirementTally = { "cumple": 0, "parcial": 0, "no-cumple": 0, "no-evaluado": 0, "no-aplicable": 0 };
  for (const item of catalog.requirements) {
    if (!(item.resultado in requirementTally)) throw new Error(`Resultado ASVS no contemplado: ${item.id}`);
    if (item.identifierPrecision !== "exacto") continue;
    requirementTally[item.resultado] += 1;
  }
  const exactRequirements = catalog.requirements.filter((item) => item.identifierPrecision === "exacto");
  const chapterRefs = catalog.requirements.filter((item) => item.identifierPrecision === "capitulo");

  const vulnerabilities = catalog.vulnerabilities || [];
  const vulnTally = { critica: 0, alta: 0, media: 0, baja: 0, informativa: 0, sin_evidencia: vulnerabilities.length === 0 };
  for (const item of vulnerabilities) {
    if (item.confirmed && vulnTally[item.severity] != null) vulnTally[item.severity] += 1;
  }

  const indicators = [
    { id: "generated", label: "Generación", value: options.generatedAt, denominator: null, definition: "Fecha UTC-3 de esta regeneración. No es la fecha de las pruebas.", href: "#/fuentes" },
    { id: "revision", label: "Revisión evaluada", value: catalog.project.revision.label, denominator: null, definition: catalog.project.revision.detail, href: "#/fuentes" },
    { id: "verdict", label: "Veredicto de gates", value: null, denominator: `${gateResults.length} gates`, definition: "Apto para prueba cuando G1 a G7 están aprobados y el manual existe. La aceptación humana queda fuera. Apto de cierre exige los ocho gates.", href: "#/gates" },
    { id: "uc-verified", label: "Casos verificados con fuente utilizable", value: useCases.filter((item) => item.estado === "VERIFICADO" && USABLE.has(item.provenance)).length, denominator: useCases.length, definition: "Estado VERIFICADO declarado o extraído. Un estado inferido no entra en este numerador.", href: "#/casos" },
    { id: "uc-inferred", label: "Casos verificados solo por inferencia", value: useCases.filter((item) => item.estado === "VERIFICADO" && item.provenance === "inferido").length, denominator: useCases.length, definition: "La inferencia no cierra el gate funcional.", href: "#/casos" },
    { id: "uc-progress", label: "Casos en progreso", value: useCaseTally["EN PROGRESO"], denominator: useCases.length, definition: "Casos cuyo estado declarado es EN PROGRESO.", href: "#/casos" },
    { id: "pillars-level3", label: "Pilares con madurez verificada", value: maturity.filter((item) => item.pillarId && item.level >= 3).length, denominator: catalog.pillars.length, definition: "Dimensión del pilar en nivel 3 o superior. No es cumplimiento del concurso.", href: "#/madurez" },
    { id: "controls", label: "Controles del catálogo", value: catalog.controls.length, denominator: catalog.controls.length, definition: "Controles internos T01–T11 registrados. El estado individual está en cada ficha.", href: "#/pilares" },
    { id: "controls-verified", label: "Controles verificados en la matriz", value: catalog.controls.filter((item) => item.estado === "VERIFICADO").length, denominator: catalog.controls.length, definition: "Estado declarado en la ficha del control, no un recálculo de ASVS.", href: "#/pilares" },
    { id: "tests-verified", label: "Pruebas verificadas", value: testTally.VERIFICADO, denominator: catalog.tests.length, definition: "Ítems SEC del catálogo con estado VERIFICADO y evidencia citada.", href: "#/pruebas" },
    { id: "tests-failed", label: "Pruebas fallidas", value: testTally.FALLIDO, denominator: catalog.tests.length, definition: "Ítems SEC con fallo registrado. Cero aquí no cubre herramientas sin reporte.", href: "#/pruebas" },
    { id: "tests-omitted", label: "Pruebas omitidas", value: testTally.OMITIDO, denominator: catalog.tests.length, definition: "Ítems SEC omitidos. El benchmark de Maven se informa aparte porque su cantidad no fue publicada.", href: "#/pruebas" },
    { id: "tests-not-run", label: "Pruebas no ejecutadas", value: testTally.NO_EJECUTADO, denominator: catalog.tests.length, definition: "Ítems SEC sin ejecución evidenciada.", href: "#/pruebas" },
    { id: "tests-partial", label: "Pruebas parciales", value: testTally.PARCIAL, denominator: catalog.tests.length, definition: "Ejecución narrada incompleta. No cuenta como verificación.", href: "#/pruebas" },
    { id: "asvs-exact", label: "ASVS exactos evaluados", value: requirementTally.cumple + requirementTally.parcial + requirementTally["no-cumple"], denominator: exactRequirements.length, definition: "Requisitos con identificador exacto cuyo resultado no es no-evaluado ni no-aplicable.", href: "#/asvs" },
    { id: "asvs-met", label: "ASVS con cumplimiento evidenciado", value: requirementTally.cumple, denominator: exactRequirements.length, definition: "Solo resultado cumple. El resumen del catálogo es una paráfrasis; el enunciado normativo queda en la fuente oficial.", href: "#/asvs" },
    { id: "vulns", label: "Vulnerabilidades confirmadas", value: "SIN EVIDENCIA", denominator: null, definition: "No hay reporte SCA, SAST ni DAST importado. La ausencia no equivale a cero hallazgos.", href: "#/suministro" },
    { id: "risks", label: "Riesgos residuales", value: catalog.risks.length, denominator: catalog.risks.length, definition: "Riesgos declarados en el catálogo, no una medición de riesgo institucional.", href: "#/amenazas" },
    { id: "maturity-min", label: "Mínimo en dimensiones críticas", value: criticalMin, denominator: 5, definition: "Mínimo entre dimensiones marcadas críticas. No es un promedio.", href: "#/madurez" },
    { id: "gates-approved", label: "Gates aprobados", value: gateResults.filter((item) => item.calculatedStatus === "APROBADO").length, denominator: gateResults.length, definition: "Estado calculado por reglas obligatorias de esta versión.", href: "#/gates" },
    { id: "gates-failed", label: "Gates fallidos", value: gateResults.filter((item) => item.calculatedStatus === "FALLIDO").length, denominator: gateResults.length, definition: "Algún criterio obligatorio evaluado no se cumple.", href: "#/gates" },
    { id: "gates-open", label: "Gates no evaluados", value: gateResults.filter((item) => item.calculatedStatus === "NO EVALUADO").length, denominator: gateResults.length, definition: "Falta evidencia para al menos un criterio obligatorio.", href: "#/gates" }
  ];

  const technicalIds = ["G1", "G2", "G3", "G4", "G5", "G6", "G7"];
  const technical = technicalIds.map((id) => gateResults.find((gate) => gate.id === id));
  const operation = gateResults.find((gate) => gate.id === "G8");
  const manual = operation?.criteria.find((item) => item.id === "G8-MANUAL");
  const human = operation?.criteria.find((item) => item.id === "G8-HUMAN");
  const technicalReady = technical.length === 7 && technical.every((gate) => gate?.calculatedStatus === "APROBADO");
  const closed = gateResults.length === 8 && gateResults.every((gate) => gate.calculatedStatus === "APROBADO") && human?.result === "PASS";
  const verdict = closed
    ? {
      value: "APTO",
      reason: "Los ocho gates están aprobados, incluida la aceptación humana.",
      criticalMinimum: criticalMin,
      provenance: "inferido"
    }
    : technicalReady && manual?.result === "PASS"
      ? {
        value: "APTO PARA PRUEBA",
        reason: "G1 a G7 están aprobados y el manual alcanza para que otra persona arranque y pruebe. La aceptación humana queda fuera de este veredicto.",
        criticalMinimum: criticalMin,
        provenance: "inferido"
      }
      : {
        value: "NO APTO",
        reason: "El cierre exige los ocho gates. Este corte no los tiene todos aprobados.",
        criticalMinimum: criticalMin,
        provenance: "inferido"
      };
  indicators.find((item) => item.id === "verdict").value = verdict.value;

  const graph = {};
  const add = (from, relation, to) => {
    const key = `${from}`;
    if (!graph[key]) graph[key] = [];
    graph[key].push({ relation, to });
    if (!graph[to]) graph[to] = [];
    graph[to].push({ relation: `inverso:${relation}`, to: from });
  };
  for (const base of catalog.bases) add(base.id, "exige", base.useCaseId);
  for (const useCase of useCases) {
    for (const id of useCase.threatIds || []) add(useCase.id, "enfrenta", id);
    for (const id of useCase.pillarIds || []) add(useCase.id, "apoya", id);
    for (const id of useCase.controlIds || []) add(useCase.id, "controla", id);
    for (const id of useCase.componentIds || []) add(useCase.id, "usa", id);
    for (const id of useCase.testIds || []) add(useCase.id, "prueba", id);
  }
  for (const control of catalog.controls) {
    for (const id of control.requirementIds || []) add(control.id, "referencia", id);
    for (const id of control.evidenceIds || []) add(control.id, "evidencia", id);
    for (const id of control.testIds || []) add(control.id, "prueba", id);
  }
  for (const test of catalog.tests) {
    for (const id of test.evidenceIds || []) add(test.id, "evidencia", id);
  }
  for (const gate of gateResults) {
    for (const criterion of gate.criteria) add(gate.id, "criterio", criterion.id);
  }

  return {
    meta: {
      name: catalog.project.name,
      generatedAt: options.generatedAt,
      revision: catalog.project.revision,
      phase: catalog.project.phase,
      note: catalog.project.note,
      model: "Evaluación interna propuesta. No es certificación ni puntaje del concurso.",
      regeneration: "Regenerar el observatorio no ejecuta pruebas de la PoC."
    },
    verdict,
    indicators,
    tallies: { useCases: useCaseTally, tests: testTally, requirements: requirementTally, vulnerabilities: vulnTally },
    gates: gateResults,
    maturity: {
      scale: LEVELS,
      dimensions: maturity,
      criticalMinimum: criticalMin,
      average: null,
      pendingHumanValidation: true
    },
    coverage: {
      exactRequirements: exactRequirements.length,
      chapterReferences: chapterRefs.length,
      chapterNote: "Las referencias de capítulo no entran en el denominador de cumplimiento."
    },
    orphans,
    issues,
    graph,
    discoveries: options.discoveries || [],
    history: options.history || [],
    threatMatrix: scoreThreats(catalog),
    catalog
  };
}

export { LEVELS, PROVENANCE };
