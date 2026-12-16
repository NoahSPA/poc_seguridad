// Propósito: contrastar madurez declarada con la semántica de su evidencia.
// Detalle: evalúa el catálogo real en memoria; luego cambia solo la procedencia de una medición nula.
// Observación: no escribe el catálogo ni prueba seguridad de la aplicación judicial.
import fs from 'node:fs';
import {loadCatalog} from '../../../observatory/scripts/lib/load.mjs';
import {evaluate} from '../../../observatory/scripts/lib/evaluate.mjs';
const catalog=loadCatalog('observatory/data');
const options={generatedAt:new Date().toISOString(),history:[]};
const before=evaluate(catalog,options);
const measurement=catalog.measurements.find(x=>x.id==='MEAS-ENCRYPT');
const original=structuredClone(measurement);
measurement.provenance='declarado';
measurement.value=null;
const after=evaluate(catalog,options);
const result={utc:options.generatedAt,command:'node docs/auditoria-seguridad/working/observatory-probe.mjs',scope:'Evaluador real con catálogo en memoria; caso negativo sintético explícito, sin persistencia',originalMeasurement:original,before:before.maturity.dimensions.map(x=>({id:x.id,level:x.level})),afterNullMeasurement:after.maturity.dimensions.map(x=>({id:x.id,level:x.level})),gates:before.gates.map(x=>({id:x.id,status:x.calculatedStatus})),verdict:before.verdict};
fs.writeFileSync('docs/auditoria-seguridad/evidence/observatory-probe.json',JSON.stringify(result,null,2));
console.log(JSON.stringify(result,null,2));
