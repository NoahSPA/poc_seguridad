import fs from "node:fs";
import path from "node:path";

const FILES = {
  project: "project.json",
  facts: "facts.json",
  bases: "bases.json",
  components: "components.json",
  relationships: "relationships.json",
  useCases: "use-cases.json",
  pillars: "pillars.json",
  controls: "controls.json",
  tests: "tests.json",
  evidence: "evidence.json",
  threats: "threats.json",
  threatContext: "threat-context.json",
  requirements: "requirements.json",
  decisions: "decisions.json",
  endpoints: "endpoints.json",
  auditEvents: "audit-events.json",
  dependencies: "dependencies.json",
  measurements: "measurements.json",
  flows: "flows.json",
  gates: "gates.json",
  maturity: "maturity.json",
  risks: "risks.json",
  vulnerabilities: "vulnerabilities.json",
  supplyScope: "supply-scope.json",
  suites: "suites.json",
  toolGaps: "tool-gaps.json",
  resilience: "resilience.json",
  crypto: "crypto.json",
  presentation: "presentation.json",
  guides: "guides.json",
  agents: "agents.json",
  inconsistencies: "inconsistencies.json",
  sources: "sources.json",
  figures: "figures.json"
};

function readEvidence(file) {
  try {
    return JSON.parse(fs.readFileSync(file, "utf8"));
  } catch (error) {
    if (error.code === "ENOENT") return null;
    throw error;
  }
}

export function loadCatalog(dir) {
  const catalog = {};
  for (const [key, name] of Object.entries(FILES)) {
    catalog[key] = JSON.parse(fs.readFileSync(path.join(dir, name), "utf8"));
  }
  const evidenceRoot = process.env.OBSERVATORY_EVIDENCE_DIR || path.resolve(dir, "../../evidence");
  catalog.supplyScope.result = readEvidence(path.join(evidenceRoot, path.relative("evidence", catalog.supplyScope.report)));
  catalog.crypto.execution = readEvidence(path.join(evidenceRoot, "crypto", "evidence-index.json"));
  catalog.crypto.metrics = readEvidence(path.join(evidenceRoot, "crypto", "transit-metrics.json"));
  const auditDir = path.resolve(dir, "../../docs/auditoria-seguridad/data");
  catalog.externalAudit = {
    source: "docs/auditoria-seguridad/data",
    hallazgos: readEvidence(path.join(auditDir, "hallazgos.json")) || [],
    cumplimiento: readEvidence(path.join(auditDir, "cumplimiento.json")) || [],
    madurez: readEvidence(path.join(auditDir, "madurez.json")),
    riesgos: readEvidence(path.join(auditDir, "riesgos.json")) || [],
    gates: readEvidence(path.join(auditDir, "security-gates.json")),
    dictamen: readEvidence(path.join(auditDir, "dictamen.json"))
  };
  return catalog;
}

export function catalogFiles() {
  return Object.values(FILES);
}
