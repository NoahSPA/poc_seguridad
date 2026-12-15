import { spawnSync } from "node:child_process";
import { writeFileSync } from "node:fs";
import { summarizeTransit, transitJfrEvents } from "./lib/transit-metrics.mjs";

const [recording, report] = process.argv.slice(2);
if (!recording || !report || !report.endsWith(".json")) {
  console.error("Uso: node observatory/scripts/export-transit-metrics.mjs grabacion.jfr informe.json");
  process.exit(2);
}
try {
  const cli = process.env.UNIJUD_JFR_BIN || "jfr";
  const result = spawnSync(cli, ["print", "--json", "--events", transitJfrEvents, recording],
    { encoding: "utf8", maxBuffer: 8 * 1024 * 1024 });
  if (result.status !== 0) throw new Error("No se pudo leer la grabación.");
  const summary = summarizeTransit(JSON.parse(result.stdout));
  writeFileSync(report, JSON.stringify(summary, null, 2) + "\n", { flag: "wx", mode: 0o600 });
  console.log("Resumen agregado Transit exportado.");
} catch {
  console.error("Exportación Transit fallida. Verifica JFR, la captura y una ruta JSON nueva.");
  process.exitCode = 1;
}
