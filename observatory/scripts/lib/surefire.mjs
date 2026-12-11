const COUNTERS = ["tests", "failures", "errors", "skipped"];

function parseTag(body) {
  const trimmed = body.trim();
  const nameMatch = /^([A-Za-z_:][\w:.-]*)/.exec(trimmed);
  if (!nameMatch) throw new Error("Etiqueta XML no reconocida.");
  const attrs = {};
  const attr = /([A-Za-z_:][\w:.-]*)\s*=\s*("([^"]*)"|'([^']*)')/g;
  let match;
  while ((match = attr.exec(trimmed))) attrs[match[1]] = match[3] ?? match[4] ?? "";
  return { name: nameMatch[1], attrs };
}

function integerAttr(attrs, key) {
  if (!(key in attrs)) return null;
  if (!/^\d+$/.test(attrs[key])) throw new Error(`Contador ${key} no es entero.`);
  return Number(attrs[key]);
}

function statusFromChild(current, child) {
  if (child === "error") return "error";
  if (child === "failure" && current !== "error") return "failed";
  if (child === "skipped" && current === "passed") return "skipped";
  return current;
}

export function parseSurefireXml(xml) {
  if (typeof xml !== "string" || xml.includes("\0")) throw new Error("El reporte Surefire no es texto.");
  const suites = [];
  const cases = [];
  const stack = [];
  let index = 0;
  while (index < xml.length) {
    const mark = xml.indexOf("<", index);
    if (mark < 0) break;
    if (xml.startsWith("<!--", mark)) {
      const end = xml.indexOf("-->", mark + 4);
      if (end < 0) throw new Error("Comentario XML sin cierre.");
      index = end + 3;
      continue;
    }
    if (xml.startsWith("<![CDATA[", mark)) {
      const end = xml.indexOf("]]>", mark + 9);
      if (end < 0) throw new Error("CDATA sin cierre.");
      index = end + 3;
      continue;
    }
    if (xml.startsWith("<?", mark)) {
      const end = xml.indexOf("?>", mark + 2);
      if (end < 0) throw new Error("Declaración XML sin cierre.");
      index = end + 2;
      continue;
    }
    const close = xml.indexOf(">", mark + 1);
    if (close < 0) throw new Error("Etiqueta XML sin cierre.");
    let raw = xml.slice(mark + 1, close).trim();
    index = close + 1;
    if (raw.startsWith("/")) {
      const name = raw.slice(1).trim().split(/\s+/)[0];
      const open = stack.pop();
      if (!open || open.name !== name) throw new Error("XML de Surefire desbalanceado.");
      if (open.record) cases.push(open.record);
      continue;
    }
    const selfClosing = raw.endsWith("/");
    if (selfClosing) raw = raw.slice(0, -1).trim();
    const tag = parseTag(raw);
    const parent = stack.length ? stack[stack.length - 1].name : null;
    if (tag.name === "testsuite" && (parent === null || parent === "testsuites")) {
      const suite = {
        name: tag.attrs.name || "",
        time: tag.attrs.time || ""
      };
      for (const key of COUNTERS) suite[key] = integerAttr(tag.attrs, key);
      suites.push(suite);
    }
    const current = stack.length ? stack[stack.length - 1].record : null;
    if (current && parent === "testcase" && (tag.name === "failure" || tag.name === "error" || tag.name === "skipped")) {
      current.status = statusFromChild(current.status, tag.name);
      if (!current.detail && typeof tag.attrs.message === "string") current.detail = tag.attrs.message.slice(0, 160);
    }
    if (tag.name === "testcase" && parent === "testsuite") {
      const record = {
        classname: tag.attrs.classname || "",
        name: tag.attrs.name || "",
        time: tag.attrs.time || "",
        status: "passed"
      };
      if (selfClosing) cases.push(record);
      else stack.push({ name: tag.name, record });
      continue;
    }
    if (!selfClosing) stack.push({ name: tag.name, record: null });
  }
  if (stack.length) throw new Error("XML de Surefire desbalanceado.");
  return { suites, cases };
}

export function secIdFromMethod(name) {
  const match = /^sec(\d{3})(?![0-9])/i.exec(name || "");
  return match ? `SEC-${match[1]}` : null;
}
