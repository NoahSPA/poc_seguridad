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
  suites: "suites.json",
  toolGaps: "tool-gaps.json",
  resilience: "resilience.json",
  crypto: "crypto.json",
  presentation: "presentation.json",
  agents: "agents.json",
  inconsistencies: "inconsistencies.json",
  sources: "sources.json"
};

export function loadCatalog(dir) {
  const catalog = {};
  for (const [key, name] of Object.entries(FILES)) {
    catalog[key] = JSON.parse(fs.readFileSync(path.join(dir, name), "utf8"));
  }
  return catalog;
}

export function catalogFiles() {
  return Object.values(FILES);
}
