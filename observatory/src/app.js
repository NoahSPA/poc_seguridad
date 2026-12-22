(function () {
  const snapshot = window.OBSERVATORY_SNAPSHOT;
  const main = document.querySelector("#contenido");
  if (!snapshot || !snapshot.indicators || !snapshot.catalog) {
    main.textContent = "La instantánea no tiene indicadores. Regenera el observatorio.";
    return;
  }
  const nav = document.querySelector("#nav");
  const catalog = snapshot.catalog;
  const routes = [
    ["", "Inicio", "layout-dashboard"],
    ["levantamiento", "Levantamiento", "list-ordered"],
    ["arquitectura", "Arquitectura", "boxes"],
    ["figuras", "Figuras", "image"],
    ["flujos", "Flujos", "workflow"],
    ["casos", "Casos de uso", "list-checks"],
    ["pilares", "Pilares", "shield"],
    ["madurez", "Madurez", "radar"],
    ["pruebas", "Pruebas", "flask-conical"],
    ["asvs", "ASVS", "scale"],
    ["amenazas", "Amenazas", "shield-alert"],
    ["rendimiento", "Rendimiento", "gauge"],
    ["gates", "Quality gates", "milestone"],
    ["apis", "APIs", "route"],
    ["auditoria", "Auditoría", "scroll-text"],
    ["criptografia", "Criptografía", "key-round"],
    ["suministro", "Suministro", "package"],
    ["decisiones", "Decisiones", "git-branch"],
    ["trazabilidad", "Trazabilidad", "network"],
    ["evidencias", "Evidencias", "file-search"],
    ["historial", "Historial", "history"],
    ["fuentes", "Fuentes", "library"],
    ["agentes", "Registro de IA", "bot"],
    ["dictamen", "Dictamen", "scale"],
    ["gobierno", "Gobierno de Datos", "database"]
  ];
  const cardClass = "rounded-xl border border-line bg-card p-5 shadow-sm";
  const stackClass = "grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3";
  const filtersClass = "mb-4 flex flex-wrap gap-2";
  const linkClass = "font-medium text-pine underline decoration-pine/30 underline-offset-2 hover:decoration-pine";
  const chipClass = "inline-flex items-center rounded-full border border-line bg-card px-3 py-1 text-sm text-ink no-underline transition hover:border-pine";
  const navIdle = "flex items-center gap-2 rounded-lg px-2.5 py-1.5 text-sm text-ink no-underline transition hover:bg-paper";
  const navOn = "flex items-center gap-2 rounded-lg bg-pine px-2.5 py-1.5 text-sm font-medium text-white no-underline dark:text-paper";
  const buttonClass = "inline-flex items-center gap-2 rounded-lg border border-line bg-card px-3 py-2 text-sm transition hover:border-pine";

  function hora(value) {
    if (value == null) return "";
    return String(value).replace(/\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})/g, function (token) {
      const date = new Date(token);
      if (Number.isNaN(date.getTime())) return token;
      const shifted = new Date(date.getTime() - 3 * 60 * 60 * 1000);
      const pad = function (n) { return String(n).padStart(2, "0"); };
      return shifted.getUTCFullYear() + "-" + pad(shifted.getUTCMonth() + 1) + "-" + pad(shifted.getUTCDate()) + "T" + pad(shifted.getUTCHours()) + ":" + pad(shifted.getUTCMinutes()) + ":" + pad(shifted.getUTCSeconds()) + "-03:00";
    });
  }

  function h(tag, attrs) {
    const node = document.createElement(tag);
    const children = Array.prototype.slice.call(arguments, 2);
    Object.entries(attrs || {}).forEach(function (entry) {
      const key = entry[0];
      const value = entry[1];
      if (key === "class") node.className = value;
      else if (key.indexOf("on") === 0 && typeof value === "function") node.addEventListener(key.slice(2), value);
      else if (value != null && value !== false) node.setAttribute(key, String(value));
    });
    children.flat().forEach(function (child) {
      if (child == null || child === false) return;
      node.append(child.nodeType ? child : document.createTextNode(String(child)));
    });
    return node;
  }

  function pill(text) {
    const tone = /APTO PARA PRUEBA|APROBADO|VERIFICADO|PASS|ok/i.test(text) ? "border-emerald-700 bg-emerald-50 text-emerald-900 dark:border-emerald-300 dark:bg-emerald-950 dark:text-emerald-100"
      : /FALLIDO|FAIL|NO APTO|PARCIAL/i.test(text) ? "border-red-800 bg-red-50 text-red-900 dark:border-red-300 dark:bg-red-950 dark:text-red-100"
      : /NO EVALUADO|NO_EJECUTADO|SIN |inferido|PENDIENTE|EN PROGRESO|MISSING/i.test(text) ? "border-amber-700 bg-amber-50 text-amber-950 dark:border-amber-200 dark:bg-amber-950 dark:text-amber-100"
      : "border-sky-800 bg-sky-50 text-sky-950 dark:border-sky-200 dark:bg-sky-950 dark:text-sky-100";
    return h("span", { class: "mr-1 inline-block rounded-full border px-2 py-0.5 text-xs " + tone }, text);
  }

  function icon(name) {
    return h("i", { "data-lucide": name, class: "size-4 shrink-0", "aria-hidden": "true" });
  }

  function link(hash, label) {
    return h("a", { href: hash, class: linkClass }, label);
  }

  function chip(hash, label) {
    return h("a", { href: hash, class: chipClass }, label);
  }

  function entityIndex() {
    const map = new Map();
    const groups = ["components", "useCases", "pillars", "controls", "tests", "evidence", "threats", "requirements", "decisions", "endpoints", "auditEvents", "dependencies", "measurements", "flows", "risks", "bases", "inconsistencies", "resilience", "vulnerabilities", "toolGaps"];
    groups.forEach(function (group) {
      (catalog[group] || []).forEach(function (item) { map.set(item.id, item); });
    });
    snapshot.gates.forEach(function (gate) { map.set(gate.id, gate); });
    snapshot.maturity.dimensions.forEach(function (item) { map.set(item.id, item); });
    return map;
  }

  const entities = entityIndex();
  const linkable = new Set(entities.keys());
  const idRe = new RegExp("(?<![A-Za-z0-9])(?:" + [...linkable].filter(function (id) { return id.length >= 2; }).sort(function (a, b) { return b.length - a.length; }).map(function (id) {
    return id.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  }).join("|") + ")(?![A-Za-z0-9])", "g");

  function expandSecRanges(text) {
    return text.replace(/SEC-(\d{3})\s*[/–—-]\s*(\d{3})/g, function (all, from, to) {
      const start = Number(from);
      const end = Number(to);
      if (end < start || end - start > 40) return all;
      const ids = [];
      for (let n = start; n <= end; n += 1) {
        const id = "SEC-" + String(n).padStart(3, "0");
        if (!linkable.has(id)) return all;
        ids.push(id);
      }
      return ids.join(", ");
    });
  }

  function linkedText(value) {
    if (value == null || value === false) return "";
    if (typeof value !== "string" && typeof value !== "number") return value;
    const text = expandSecRanges(String(value));
    const pieces = text.split(/\s*,\s*|\s+y\s+/);
    if (pieces.length > 1 && pieces.every(function (part) { return linkable.has(part); })) {
      return pieces.flatMap(function (part, index) {
        return index ? [", ", link("#/ficha/" + encodeURIComponent(part), part)] : [link("#/ficha/" + encodeURIComponent(part), part)];
      });
    }
    const parts = [];
    let last = 0;
    idRe.lastIndex = 0;
    let match;
    while ((match = idRe.exec(text))) {
      if (match.index > last) parts.push(text.slice(last, match.index));
      parts.push(link("#/ficha/" + encodeURIComponent(match[0]), match[0]));
      last = match.index + match[0].length;
    }
    if (!parts.length) return text;
    if (last < text.length) parts.push(text.slice(last));
    return parts;
  }

  function refs(ids) {
    return h("p", { class: "flex flex-wrap gap-2" }, (ids || []).map(function (id) {
      return link("#/ficha/" + encodeURIComponent(id), id);
    }));
  }

  function banner() {
    return h("section", { class: "relative mb-6 overflow-hidden rounded-2xl border border-line bg-card shadow-sm" },
      h("div", { class: "h-1 bg-pine" }),
      h("div", { class: "flex flex-col gap-6 p-6 lg:flex-row lg:items-stretch lg:justify-between lg:p-7" },
        h("div", { class: "min-w-0 max-w-4xl" },
          h("div", { class: "flex flex-wrap items-center gap-x-3 gap-y-1 text-[11px] font-medium uppercase tracking-[0.14em] text-muted" },
            h("span", {}, "Estado del corte"),
            h("span", { class: "text-line" }, "·"),
            h("span", {}, hora(snapshot.meta.generatedAt), " UTC-3"),
            h("span", { class: "text-line" }, "·"),
            h("span", {}, snapshot.meta.revision.label),
            h("span", { class: "text-line" }, "·"),
            h("span", { class: "observatory-version", title: "Versión generada del Observatorio" }, "Versión " + String(snapshot.meta.generatedAt || "sin versión").replace(/[^0-9]/g, "").slice(0, 12))
          ),
          h("h2", { class: "mb-2 mt-3 text-3xl font-semibold tracking-tight text-ink" }, "Estado actual de la PoC"),
          h("p", { class: "mb-0 mt-5 text-xs leading-5 text-muted" }, snapshot.meta.regeneration, " ", snapshot.meta.model)
        ),
        h("div", { class: "flex min-w-64 flex-col justify-between rounded-xl border border-line bg-paper px-5 py-4 lg:max-w-xs" },
          h("div", {},
            h("p", { class: "m-0 text-[11px] font-semibold uppercase tracking-[0.14em] text-muted" }, "Veredicto del corte"),
            h("p", { class: "my-3" }, pill(snapshot.verdict.value))
          ),
          h("p", { class: "m-0 text-sm leading-6 text-muted" }, snapshot.verdict.reason)
        )
      )
    );
  }

  const liveCharts = [];

  function chartColors() {
    const dark = document.documentElement.getAttribute("data-theme") === "dark";
    return {
      text: dark ? "#e8eef6" : "#0f172a",
      muted: dark ? "#94a3b8" : "#64748b",
      card: dark ? "#111827" : "#ffffff",
      pine: dark ? "#2dd4bf" : "#0f766e",
      amber: dark ? "#fbbf24" : "#b45309",
      red: dark ? "#f87171" : "#b91c1c",
      slate: dark ? "#94a3b8" : "#64748b",
      split: dark ? "#243044" : "#e2e8f0"
    };
  }

  function tooltip(colors) {
    return { trigger: "axis", backgroundColor: colors.card, borderColor: colors.split, textStyle: { color: colors.text } };
  }

  function axis(colors, label) {
    return {
      axisLabel: Object.assign({ color: colors.muted }, label || {}),
      axisLine: { lineStyle: { color: colors.split } },
      splitLine: { lineStyle: { color: colors.split } }
    };
  }

  function chartHost(option, label, boxClass) {
    const host = h("div", { class: (boxClass || "h-80") + " w-full", role: "img", "aria-label": label });
    queueMicrotask(function () {
      if (!host.isConnected || !window.echarts) return;
      const chart = window.echarts.init(host, null, { renderer: "canvas" });
      chart.setOption(option());
      liveCharts.push(chart);
    });
    return host;
  }

  function testChartOption() {
    const colors = chartColors();
    const tally = snapshot.tallies.tests;
    return {
      backgroundColor: "transparent",
      textStyle: { color: colors.text, fontFamily: "Segoe UI, system-ui, sans-serif" },
      tooltip: tooltip(colors),
      grid: { left: 36, right: 8, top: 12, bottom: 28 },
      xAxis: Object.assign({ type: "category", data: ["Verificadas", "Parciales", "No ejecutadas", "Fallidas", "Omitidas"] }, axis(colors, { interval: 0 })),
      yAxis: Object.assign({ type: "value", min: 0, minInterval: 1 }, axis(colors)),
      series: [{ type: "bar", barMaxWidth: 42, data: [
        { value: tally.VERIFICADO, itemStyle: { color: colors.pine, borderRadius: [6, 6, 0, 0] } },
        { value: tally.PARCIAL, itemStyle: { color: colors.amber, borderRadius: [6, 6, 0, 0] } },
        { value: tally.NO_EJECUTADO, itemStyle: { color: colors.slate, borderRadius: [6, 6, 0, 0] } },
        { value: tally.FALLIDO, itemStyle: { color: colors.red, borderRadius: [6, 6, 0, 0] } },
        { value: tally.OMITIDO, itemStyle: { color: colors.split, borderRadius: [6, 6, 0, 0] } }
      ] }]
    };
  }

  function gateChartOption() {
    const colors = chartColors();
    const names = ["APROBADO", "FALLIDO", "NO EVALUADO", "BLOQUEADO"];
    const counts = { APROBADO: 0, FALLIDO: 0, "NO EVALUADO": 0, BLOQUEADO: 0 };
    snapshot.gates.forEach(function (gate) { counts[gate.calculatedStatus] += 1; });
    return {
      backgroundColor: "transparent",
      textStyle: { color: colors.text, fontFamily: "Segoe UI, system-ui, sans-serif" },
      tooltip: tooltip(colors),
      grid: { left: 36, right: 8, top: 12, bottom: 28 },
      xAxis: Object.assign({ type: "category", data: names }, axis(colors, { interval: 0 })),
      yAxis: Object.assign({ type: "value", min: 0, minInterval: 1 }, axis(colors)),
      series: [{ type: "bar", barMaxWidth: 48, data: [
        { value: counts.APROBADO, itemStyle: { color: colors.pine, borderRadius: [6, 6, 0, 0] } },
        { value: counts.FALLIDO, itemStyle: { color: colors.red, borderRadius: [6, 6, 0, 0] } },
        { value: counts["NO EVALUADO"], itemStyle: { color: colors.amber, borderRadius: [6, 6, 0, 0] } },
        { value: counts.BLOQUEADO, itemStyle: { color: colors.slate, borderRadius: [6, 6, 0, 0] } }
      ] }]
    };
  }

  function maturityChartOption() {
    const colors = chartColors();
    const items = snapshot.maturity.dimensions;
    return {
      backgroundColor: "transparent",
      textStyle: { color: colors.text, fontFamily: "Segoe UI, system-ui, sans-serif" },
      legend: { data: ["Nivel actual", "Nivel objetivo"], textStyle: { color: colors.text }, top: 0 },
      tooltip: tooltip(colors),
      grid: { left: 188, right: 16, top: 36, bottom: 8 },
      xAxis: Object.assign({ type: "value", min: 0, max: 5, interval: 1 }, axis(colors)),
      yAxis: Object.assign({ type: "category", inverse: true, data: items.map(function (item) { return item.name; }) }, axis(colors, { width: 170, overflow: "truncate" })),
      series: [
        { name: "Nivel actual", type: "bar", barMaxWidth: 12, data: items.map(function (item) { return item.level; }), itemStyle: { color: colors.pine, borderRadius: [0, 4, 4, 0] } },
        { name: "Nivel objetivo", type: "bar", barMaxWidth: 12, data: items.map(function (item) { return item.target; }), itemStyle: { color: colors.amber, opacity: 0.55, borderRadius: [0, 4, 4, 0] } }
      ]
    };
  }

  function latencyChartOption() {
    const colors = chartColors();
    const rows = catalog.measurements.filter(function (item) {
      return item.metric === "p95_ms" && typeof item.value === "number" && typeof item.threshold === "number" && (item.provenance === "extraido" || item.provenance === "declarado");
    });
    return {
      backgroundColor: "transparent",
      textStyle: { color: colors.text, fontFamily: "Segoe UI, system-ui, sans-serif" },
      legend: { data: ["Medido", "Umbral"], textStyle: { color: colors.text }, top: 0 },
      tooltip: tooltip(colors),
      grid: { left: 40, right: 8, top: 36, bottom: 64 },
      xAxis: Object.assign({ type: "category", data: rows.map(function (item) { return item.name; }) }, axis(colors, { interval: 0, width: 120, overflow: "break" })),
      yAxis: Object.assign({ type: "value", min: 0, name: "ms", nameTextStyle: { color: colors.muted } }, axis(colors)),
      series: [
        { name: "Medido", type: "bar", barMaxWidth: 28, data: rows.map(function (item) { return item.value; }), itemStyle: { color: colors.pine, borderRadius: [6, 6, 0, 0] } },
        { name: "Umbral", type: "bar", barMaxWidth: 28, data: rows.map(function (item) { return item.threshold; }), itemStyle: { color: colors.amber, borderRadius: [6, 6, 0, 0] } }
      ]
    };
  }

  function metricValue(item) {
    return item.denominator == null ? String(item.value) : item.value + " de " + item.denominator;
  }

  function metricCard(item) {
    return h("a", { class: "block rounded-xl border border-line bg-card p-4 no-underline shadow-sm transition hover:border-pine", href: item.href },
      h("span", { class: "block text-[11px] font-medium uppercase tracking-[0.12em] text-muted" }, item.label),
      h("strong", { class: "mt-2 block text-2xl font-semibold tracking-tight" }, metricValue(item)),
      h("span", { class: "mt-2 block text-sm leading-5 text-muted" }, item.definition)
    );
  }

  function dashboard() {
    const mappedApiIds = new Set(["API-UI", "API-PERFIL", "API-MODELO-PERMISOS", "API-MODELO-CAUSAS", "API-MODELO-ALTA", "API-MODELO-MODIFICAR", "API-MODELO-DOCUMENTOS", "API-MODELO-DESCARGA", "API-MODELO-RESERVA", "API-MODELO-LEVANTAR", "API-MODELO-AUTORIZAR", "API-MODELO-REVOCAR", "API-MODELO-SIMULAR", "API-MODELO-REGLAS", "API-MODELO-ROL", "API-MODELO-ROL-CIERRE", "API-MODELO-USUARIO", "API-MODELO-USUARIO-BAJA", "API-MODELO-CATALOGO-PERMISOS", "API-MODELO-ROL-DEFINICION", "API-MODELO-PERMISO"]);
    const testsForEndpoint = function (item) { return item.testIds.length ? item.testIds : (mappedApiIds.has(item.id) ? ["ASOCIACION-EFECTIVA"] : []); };
    const rest = snapshot.indicators;
    const evidenceWithSource = catalog.evidence.filter(function (item) { return item.provenance === "extraido" || item.provenance === "declarado"; }).length;
    const apiWithDeclaredTests = catalog.endpoints.filter(function (item) { return (item.testIds || []).length > 0; }).length;
    const threatItems = snapshot.threatMatrix.items || [];
    const threatClosed = threatItems.filter(function (item) { return item.coverageStatus === "MITIGADA"; }).length;
    const threatOpen = threatItems.length - threatClosed;
    const pillarsVerified = catalog.pillars.filter(function (item) { return /VERIFICADO|MITIGADA/i.test(item.estado || ""); }).length;
    const dashboardKpis = [
      { label: "Casos de uso", value: catalog.useCases.length, denominator: catalog.useCases.filter(function (item) { return item.estado === "VERIFICADO"; }).length, definition: "Total del catálogo · verificados", href: "#/casos" },
      { label: "Pruebas SEC", value: snapshot.tallies.tests.VERIFICADO, denominator: catalog.tests.length, definition: "Verificadas · total catalogado", href: "#/pruebas" },
      { label: "Evidencias utilizables", value: evidenceWithSource, denominator: catalog.evidence.length, definition: "Declaradas o extraídas · total", href: "#/evidencias" },
      { label: "Pilares", value: pillarsVerified, denominator: catalog.pillars.length, definition: "Verificados o mitigados · total", href: "#/pilares" },
      { label: "Amenazas", value: threatOpen, denominator: threatItems.length, definition: "Con residual abierto · total", href: "#/amenazas" },
      { label: "Pruebas API declaradas", value: apiWithDeclaredTests, denominator: catalog.endpoints.length, definition: "IDs de prueba escritos explícitamente en el inventario", href: "#/apis" },
      { label: "Rutas con cobertura asociada", value: catalog.endpoints.filter(function (item) { return testsForEndpoint(item).length > 0; }).length, denominator: catalog.endpoints.length, definition: "Incluye asociaciones efectivas del Observatorio; no equivale a ejecución E2E", href: "#/apis" },
      { label: "Rutas con brecha", value: catalog.endpoints.filter(function (item) { return !testsForEndpoint(item).length || item.gaps.length; }).length, denominator: catalog.endpoints.length, definition: "Requieren cierre documental, evidencia o E2E", href: "#/apis" },
      { label: "Gates aprobados", value: snapshot.gates.filter(function (item) { return item.calculatedStatus === "APROBADO"; }).length, denominator: snapshot.gates.length, definition: "Estado calculado · todos los gates", href: "#/gates" },
      { label: "Madurez crítica mínima", value: snapshot.maturity.criticalMinimum, denominator: 5, definition: "Mínimo entre dimensiones críticas", href: "#/madurez" },
      { label: "ASVS exactos", value: snapshot.indicators.find(function (item) { return item.id === "asvs-exact"; }).value, denominator: snapshot.coverage.exactRequirements, definition: "Requisitos exactos evaluados", href: "#/asvs" },
      { label: "Eventos auditables", value: catalog.auditEvents.length, denominator: null, definition: "Eventos del catálogo centralizado", href: "#/auditoria" },
      { label: "Dependencias", value: catalog.dependencies.length, denominator: null, definition: "Inventario de dependencias", href: "#/suministro" },
      { label: "Veredicto", value: snapshot.verdict.value, denominator: null, definition: snapshot.verdict.reason, href: "#/dictamen" }
    ];
    return [
      banner(),
      h("section", { class: "mb-6" },
        h("div", { class: "mb-3 flex items-end justify-between gap-3" },
          h("div", {}, h("h2", { class: "m-0 text-lg" }, "Dashboard de control"), h("p", { class: "m-0 text-sm text-muted" }, "Lectura consolidada del catálogo, pruebas, riesgos y gates de esta instantánea.")),
          link("#/trazabilidad", "Ver trazabilidad")
        ),
        h("div", { class: "grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4" }, dashboardKpis.map(metricCard))
      ),
      h("section", { class: "mb-6 grid grid-cols-1 gap-3 xl:grid-cols-2" },
        h("article", { class: cardClass },
          h("h2", { class: "mb-1 text-base" }, "Pruebas del catálogo"),
          h("p", { class: "mb-2 mt-0 text-sm text-muted" }, "Recuento del catálogo. Cero fallidas no cubre herramientas sin reporte."),
          chartHost(testChartOption, "Barras de pruebas por resultado", "h-72")
        ),
        h("article", { class: cardClass },
          h("h2", { class: "mb-1 text-base" }, "Quality gates"),
          h("p", { class: "mb-2 mt-0 text-sm text-muted" }, "Estado calculado. G8 puede quedar sin evaluar: la aceptación humana es otro proceso."),
          chartHost(gateChartOption, "Barras de gates por estado", "h-72")
        )
      ),
      h("section", { class: "mb-6" },
        h("h2", { class: "text-base" }, "Resto de indicadores"),
        table(["Indicador", "Valor", "Lectura"], rest.map(function (item) {
          return [link(item.href, item.label), metricValue(item), item.definition];
        }))
      ),
      h("div", { class: "mb-6 grid grid-cols-1 gap-3 lg:grid-cols-3" },
        h("section", { class: cardClass }, h("h2", { class: "text-base" }, "Fortalezas"), list(catalog.project.strengths)),
        h("section", { class: cardClass }, h("h2", { class: "text-base" }, "Debilidades"), list(catalog.project.weaknesses)),
        h("section", { class: cardClass }, h("h2", { class: "text-base" }, "Próximos hitos"), list(catalog.project.milestones))
      ),
      h("section", { class: cardClass },
        h("h2", { class: "text-base" }, "Conflictos entre fuentes"),
        h("p", { class: "text-sm text-muted" }, "Estas diferencias se conservan. No se eligió en silencio la versión más favorable."),
        table(["ID", "Detalle"], catalog.inconsistencies.map(function (item) {
          return [link("#/ficha/" + item.id, item.id), item.detail];
        }))
      )
    ];
  }

  function list(items) {
    return h("ul", { class: "list-disc space-y-1 pl-5 text-sm" }, items.map(function (item) { return h("li", {}, item); }));
  }

  function table(headers, rows, tableClass) {
    return h("div", { class: "overflow-x-auto rounded-xl border border-line" },
      h("table", { class: "w-full border-collapse bg-card text-left text-sm [&_tr:last-child_td]:border-b-0 " + (tableClass || "") },
        h("caption", { class: "sr-only" }, headers[0]),
        h("thead", {}, h("tr", {}, headers.map(function (header) { return h("th", { scope: "col", class: "border-b border-line bg-paper px-3 py-2.5 text-xs font-medium uppercase tracking-wide text-muted" }, header); }))),
        h("tbody", {}, rows.map(function (row) {
          return h("tr", { class: "hover:bg-paper/70" }, row.map(function (cell) { return h("td", { class: "border-b border-line px-3 py-2.5 align-top" }, linkedText(cell)); }));
        }))
      )
    );
  }

  function architecture() {
    const view = new URLSearchParams(location.hash.split("?")[1] || "").get("vista") || "context";
    const selected = new URLSearchParams(location.hash.split("?")[1] || "").get("id");
    const views = [
      ["context", "C4 contexto"],
      ["container", "C4 contenedores"],
      ["component", "C4 componentes"],
      ["infra", "Infraestructura"],
      ["security", "Seguridad"]
    ];
    const nodes = catalog.components.filter(function (item) {
      return (item.views || []).indexOf(view) >= 0 && item.place && item.place[view];
    });
    const ids = new Set(nodes.map(function (item) { return item.id; }));
    const edges = catalog.relationships.filter(function (item) {
      return item.views.indexOf(view) >= 0 && ids.has(item.from) && ids.has(item.to);
    });
    const neighbors = new Set();
    edges.forEach(function (edge) {
      if (edge.from === selected || edge.to === selected) {
        neighbors.add(edge.from);
        neighbors.add(edge.to);
      }
    });
    const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    svg.setAttribute("viewBox", "0 0 920 560");
    svg.setAttribute("role", "img");
    svg.setAttribute("class", "arch mb-4 rounded-lg border border-line");
    svg.setAttribute("aria-label", "Diagrama " + view);
    edges.forEach(function (edge) {
      const from = nodes.find(function (item) { return item.id === edge.from; }).place[view];
      const to = nodes.find(function (item) { return item.id === edge.to; }).place[view];
      const line = document.createElementNS("http://www.w3.org/2000/svg", "line");
      line.setAttribute("x1", from.x + 80);
      line.setAttribute("y1", from.y + 24);
      line.setAttribute("x2", to.x + 80);
      line.setAttribute("y2", to.y + 24);
      if (!edge.implemented) line.setAttribute("stroke-dasharray", "4 3");
      svg.append(line);
    });
    nodes.forEach(function (item) {
      const point = item.place[view];
      const rect = document.createElementNS("http://www.w3.org/2000/svg", "rect");
      rect.setAttribute("x", point.x);
      rect.setAttribute("y", point.y);
      rect.setAttribute("width", "170");
      rect.setAttribute("height", "48");
      rect.setAttribute("rx", "6");
      if (!item.implemented) rect.setAttribute("class", "proposed");
      if (item.id === selected) rect.setAttribute("class", ((rect.getAttribute("class") || "") + " selected").trim());
      else if (neighbors.has(item.id)) rect.setAttribute("class", ((rect.getAttribute("class") || "") + " neighbor").trim());
      const text = document.createElementNS("http://www.w3.org/2000/svg", "text");
      text.setAttribute("x", point.x + 8);
      text.setAttribute("y", point.y + 28);
      text.textContent = item.name.slice(0, 24);
      svg.append(rect, text);
    });
    const current = entities.get(selected);
    return [
      h("h2", {}, "Arquitectura"),
      h("p", {}, "Línea continua: relación en uso. Línea cortada: relación no implementada. Recuadro cortado: componente no implementado."),
      h("div", { class: filtersClass }, views.map(function (item) {
        return chip("#/arquitectura?vista=" + item[0], item[1]);
      })),
      svg,
      h("div", { class: filtersClass }, nodes.map(function (item) {
        return chip("#/arquitectura?vista=" + view + "&id=" + encodeURIComponent(item.id), item.name);
      })),
      current ? componentCard(current) : h("p", {}, "Elige un componente para ver su ficha.")
    ];
  }

  function componentCard(item) {
    return h("article", { class: cardClass },
      h("h3", {}, item.name),
      pill(item.implemented ? "Implementado" : "No implementado"),
      pill(item.lifecycle || item.verification || "sin estado"),
      pill(item.approval || "sin aprobación formal"),
      h("p", {}, item.responsibility || item.detail || ""),
      h("p", { class: "technical" }, "Tecnología: ", item.technology || "sin dato", ". Versión: ", item.version || "sin dato"),
      h("p", { class: "technical" }, "Código: ", (item.code || []).join(", ") || "sin ruta"),
      h("h3", {}, "Controles, pruebas y decisiones"),
      refs([].concat(item.controlIds || [], item.testIds || [], item.decisionIds || [], item.threatIds || [], item.useCaseIds || [])),
      h("h3", {}, "Riesgos"),
      list(item.risks || ["Sin riesgo declarado en la ficha."])
    );
  }

  function flows() {
    const id = location.hash.split("/")[2];
    const flow = catalog.flows.find(function (item) { return item.id === id; }) || catalog.flows[0];
    return [
      h("h2", {}, "Flujos"),
      h("p", { class: cardClass + " mb-3" }, "Recorrido explicativo. No es una ejecución contra la aplicación. Si hay una evidencia, está identificada en el paso."),
      h("div", { class: filtersClass }, catalog.flows.map(function (item) {
        return chip("#/flujos/" + item.id, item.title);
      })),
      h("article", { class: cardClass },
        h("h3", {}, flow.title),
        refs(flow.evidenceIds),
        h("ol", {}, flow.stages.map(function (stage) {
          return h("li", { class: cardClass + " mb-3 border-l-4 border-l-pine" },
            h("strong", {}, stage.component),
            h("p", {}, "Procesa: ", stage.processes),
            h("p", {}, "Control: ", stage.control),
            h("p", {}, "Resultados: ", stage.results.join(", ")),
            h("p", {}, "Denegación: ", stage.deny),
            h("p", {}, "Auditoría: ", stage.audit),
            h("p", {}, "Evidencia: ", stage.evidence || "sin evidencia de este paso")
          );
        }))
      )
    ];
  }

  function cases() {
    const params = new URLSearchParams(location.hash.split("?")[1] || "");
    if (params.get("modo") === "presentacion") return presentacionCasos();
    return [
      h("h2", {}, "Casos de uso"),
      h("p", {}, "Un caso inferido no cierra el gate, aunque sus pruebas citadas estén narradas."),
      h("p", {}, link("#/casos?modo=presentacion", "Abrir el recorrido de demostración")),
      table(["Caso", "Estado", "Procedencia", "Criterio"], catalog.useCases.map(function (item) {
        return [link("#/ficha/" + item.id, item.id + " " + item.nombre), pill(item.estado), pill(item.provenance), item.criterios];
      }))
    ];
  }

  function presentacionCasos() {
    document.body.classList.add("presenting");
    const obligatorios = catalog.useCases.filter(function (item) { return item.obligatorio; });
    const resto = catalog.useCases.filter(function (item) { return !item.obligatorio; });
    const slides = obligatorios.concat([{ id: "CIERRE", nombre: "Casos adicionales", estado: "VERIFICADO", objetivo: "Quedan fuera del recorrido obligatorio.", flujo: resto.map(function (item) { return item.id; }).join(", "), criterios: "No sustituyen a UC-01–UC-07." }]);
    let index = 0;
    const box = h("section", { class: cardClass });
    function draw() {
      const item = slides[index];
      const cierre = item.id === "CIERRE";
      box.replaceChildren(
        h("p", { class: "m-0 text-xs uppercase tracking-wide text-muted" }, "Demostración · " + (index + 1) + " de " + slides.length),
        h("h2", {}, cierre ? item.nombre : item.id + " " + item.nombre),
        pill(item.estado),
        h("p", {}, item.objetivo || ""),
        h("p", {}, item.flujo || ""),
        h("p", { class: "text-sm text-muted" }, item.criterios || ""),
        h("div", { class: "mt-4 flex flex-wrap gap-2" },
          h("button", { type: "button", class: buttonClass, onclick: function () { index = Math.max(0, index - 1); draw(); } }, "Anterior"),
          h("button", { type: "button", class: buttonClass, onclick: function () { index = Math.min(slides.length - 1, index + 1); draw(); } }, "Siguiente"),
          h("button", { type: "button", class: buttonClass, onclick: close }, "Cerrar")
        )
      );
    }
    function onKey(event) {
      if (event.key === "ArrowRight") index = Math.min(slides.length - 1, index + 1);
      if (event.key === "ArrowLeft") index = Math.max(0, index - 1);
      if (event.key === "Escape") return close();
      draw();
    }
    function close() {
      document.body.classList.remove("presenting");
      document.removeEventListener("keydown", onKey);
      window.__casoKeys = null;
      location.hash = "#/casos";
    }
    window.__casoKeys = onKey;
    document.addEventListener("keydown", onKey);
    draw();
    return [box];
  }

  function levelCompare(level, target) {
    const gap = Math.max(0, target - level);
    return h("div", { class: "min-w-[11rem]" },
      h("div", { class: "mb-1 flex items-baseline justify-between gap-3 text-xs" },
        h("span", {}, h("span", { class: "text-base font-semibold text-pine" }, String(level)), " ahora"),
        h("span", { class: "text-muted" }, "objetivo ", h("span", { class: "text-base font-semibold text-amber-800 dark:text-amber-200" }, String(target)))
      ),
      h("div", { class: "flex gap-1", role: "img", "aria-label": "Nivel " + level + " de 5. Objetivo " + target + "." }, [1, 2, 3, 4, 5].map(function (step) {
        const reached = step <= level;
        const pending = step > level && step <= target;
        const mark = reached ? "bg-pine" : pending ? "bg-amber-300 dark:bg-amber-700" : "bg-line";
        return h("span", { class: "h-2 flex-1 rounded-full " + mark });
      })),
      h("p", { class: "mb-0 mt-1 text-xs " + (gap ? "text-muted" : "text-pine") }, gap ? "Faltan " + gap : "En el objetivo")
    );
  }

  function pillars() {
    const detailByPillar = {
      A: {
        achieved: ["T01–T03: sesión de servidor, cookie restringida, CSRF, logout, expiración y revocación (VERIFICADO; evidencia EV-SEC-002)."],
        outOfScope: ["IdP institucional real; la PoC usa identidad sintética local."],
        remaining: ["Definir el contrato del IdP autorizado y repetir las pruebas de sesión, expiración y revocación en esa integración."],
        minimum: ["TLS vigente", "Sesión opaca server-side", "Cookie HttpOnly, Secure y SameSite", "Expiración, logout y revocación probados"],
        practices: ["No guardar credenciales, PII ni autoridad en el navegador", "Aplicar regeneración de sesión al autenticar", "Registrar intentos sin filtrar la existencia de usuarios"],
        replication: ["Integrar el IdP mediante un adaptador reemplazable", "Definir secretos y configuración fuera del código", "Repetir pruebas 401, logout, expiración y fijación de sesión"]
      },
      B: {
        achieved: ["T05–T06: autorización server-side por rol, tribunal, recurso y grants vigentes; delegación, expiración, revocación e IDOR (VERIFICADO; SEC-003–SEC-012, SEC-029–SEC-031)."],
        outOfScope: ["Proyección de campos distinta por persona dentro del mismo DTO."],
        remaining: ["Definir proyecciones por sujeto/campo y ampliar las pruebas BOLA/BFLA a todas las rutas y recursos."],
        minimum: ["Decisión server-side por identidad, acción, recurso y contexto", "Deny by default", "Permisos efectivos reevaluados en cada solicitud", "Pruebas IDOR/BOLA/BFLA"],
        practices: ["No confiar en rol, tribunal o ID enviados por el cliente", "Separar PEP, PDP y dominio", "Registrar denegaciones con razón técnica sin revelar datos sensibles"],
        replication: ["Mantener un contrato único de autorización", "Versionar políticas y catálogo de permisos", "Usar fixtures sintéticos para probar grants, revocación y expiración"]
      },
      C: {
        achieved: ["T09: validación de entradas, límites por ruta y desafío Ed25519 de un solo uso ligado a sesión/acción/recurso (VERIFICADO; SEC-015, SEC-025, SEC-027)."],
        outOfScope: ["Prueba de posesión física mediante WebAuthn; se usa desafío sintético."],
        remaining: ["Evaluar WebAuthn con registro, autenticador, recuperación y pruebas de replay en el flujo sensible."],
        minimum: ["Validación estricta de entrada", "Protección CSRF en mutaciones", "Rate limit para login y contenido sensible", "Desafío de un solo uso con expiración y contexto"],
        practices: ["Rechazar replay, payloads desconocidos y límites excedidos", "Fallos cerrados ante incertidumbre", "No implementar primitivas criptográficas propias"],
        replication: ["Preferir WebAuthn o un estándar institucional", "Documentar límites por endpoint", "Probar abuso y recuperación, no solo el camino positivo"]
      },
      D: {
        achieved: ["T02, T03, T04 y T10: CSP/configuración, CSRF, headers, DTO mínimo y renderizado sin inyección HTML (VERIFICADO; SEC-014, SEC-026)."],
        outOfScope: ["Reporte operativo de CSP y señales Sec-Fetch para las lecturas GET."],
        remaining: ["Capturar/revisar reportes CSP y decidir el tratamiento de Sec-Fetch sin romper clientes legítimos."],
        minimum: ["CSP explícita", "Renderizado seguro sin innerHTML para datos no confiables", "Headers de seguridad", "Guards solo como UX; autorización en servidor"],
        practices: ["DTOs mínimos y mensajes de error sin información interna", "No guardar tokens o credenciales en localStorage", "Probar XSS, deep links y manipulación del cliente"],
        replication: ["Servir front y API con origen y política documentados", "Automatizar revisión de headers y CSP", "Mantener pruebas E2E de navegación no autorizada"]
      },
      E: {
        achieved: ["T07: sobre AES-256-GCM, ciphertext en BD, integridad, fallo cerrado y reenvoltura de KEK (VERIFICADO en corte sintético; SEC-017–SEC-019, SEC-033)."],
        outOfScope: ["Integración con KMS institucional administrado."],
        remaining: ["Implementar el adaptador KMS autorizado, rotación operativa y publicar medición reproducible de cifrado/descifrado."],
        minimum: ["AES-GCM mediante biblioteca estándar", "DEK por objeto/versión", "Nonce único por clave", "AAD estable, integridad y KEK fuera del código", "Descifrado solo después de autorizar"],
        practices: ["Nunca persistir plaintext reservado", "Fallos de clave o integridad deben bloquear la entrega", "Separar custodios, rotación y permisos de lectura"],
        replication: ["Usar un KeyProvider con contrato estable", "Registrar key version y metadatos sin secretos", "Probar lectura directa de BD, corrupción y rotación"]
      },
      F: {
        achieved: ["T08/T10: request ID, separación de logs técnicos y auditoría, y ausencia de secretos en los escenarios muestreados (VERIFICADO; GAP-LOG-SECRETS)."],
        outOfScope: ["Colectores externos y entrega reservada en Oracle fuera de la muestra."],
        remaining: ["Repetir GAP-LOG-SECRETS con Oracle y colectores de demostración, incluyendo retención y alertas."],
        minimum: ["Request ID generado server-side", "Logs operacionales separados de auditoría", "Exclusión de secretos y contenido reservado", "UTC y formato estructurado"],
        practices: ["No usar logs técnicos como evidencia forense", "Redactar credenciales, tokens y datos sensibles", "Definir retención, acceso y monitoreo"],
        replication: ["Probar el pipeline completo, no solo la aplicación", "Conservar muestras y hashes de evidencia", "Repetir la revisión al cambiar rutas o configuración"]
      },
      G: {
        achieved: ["T08: eventos server-side, pesquisa restringida al auditor, consulta auditada, denegación ante falla crítica y separación de privilegios (VERIFICADO/narrado; SEC-022–SEC-024, SEC-032)."],
        outOfScope: ["Política institucional de retención y control frente a un DBA privilegiado."],
        remaining: ["Aprobar retención, probar restauración/consulta en Oracle y documentar separación y monitoreo del DBA."],
        minimum: ["Eventos append-only", "Usuario, sesión, acción, recurso, resultado, UTC, IP y User-Agent", "Auditoría antes de entregar reservado", "Pesquisa restringida y auditada"],
        practices: ["Separar escritura y lectura", "Registrar decisiones y resultados reales", "Bloquear entrega si falla la auditoría obligatoria"],
        replication: ["Definir catálogo de eventos antes de implementar", "Probar persistencia, reinicio, pesquisa y retención", "Documentar límites frente a DBA y operadores de infraestructura"]
      },
      H: {
        achieved: ["T01/T04/T05: inventario funcional, deny default, DTO mínimo y rechazo de identidad/rol/tribunal del cliente (VERIFICADO en evidencias históricas). El contrato actual OpenAPI/runtime/inventario contrasta 47/47 rutas; T11 sigue NO EVALUADO para el corte actual."],
        outOfScope: ["Evaluación ítem a ítem de OWASP API Security Top 10 y autorización E2E completa del árbol actual."],
        remaining: ["Migrar todos los endpoints del modelo al PEP común y automatizar BOLA/BFLA, mass assignment y 401/403 sobre las 47 rutas."],
        minimum: ["Inventario de endpoints", "DTO mínimo y validado", "Deny default", "Respuestas 401/403 consistentes", "Control de mass assignment"],
        practices: ["Mantener contrato, código y pruebas sincronizados", "No aceptar autoridad desde el cliente", "Proteger endpoints operacionales"],
        replication: ["Regenerar inventario en cada corte", "Incluir pruebas negativas en CI", "Usar OpenAPI como revisión, no como sustituto de autorización", "Ampliar G5 en una implementación institucional: dependencias, plugins, CI/CD, procedencia y firma de artefactos, repositorios centralizados y SBOM verificable"]
      },
      I: {
        achieved: ["T09/T11: fallos cerrados de autorización, auditoría y claves, más mediciones publicadas para el alcance ejecutado (VERIFICADO/PARCIAL según métrica)."],
        outOfScope: ["Carga de 25/50 sesiones y agregado oficial de CPU/memoria."],
        remaining: ["Ejecutar esas cargas con controles activos y publicar p95, errores, CPU y memoria sin relajar seguridad."],
        minimum: ["Medir con autenticación, autorización, cifrado y auditoría activos", "Definir p95, errores y umbrales", "Medir recuperación y fallos cerrados", "Publicar entorno y tamaño de muestra"],
        practices: ["No convertir rendimiento en motivo para desactivar controles", "Separar mediciones declaradas de ejecutadas", "Comparar costo de seguridad con una línea base explícita"],
        replication: ["Versionar scripts y datos sintéticos", "Repetir en el entorno objetivo", "Conservar resultados, configuración, fecha UTC y commit evaluado", "Definir evaluación continua de vulnerabilidades, aislamiento de builds, protección de secretos, responsables, plazos y aceptación institucional de excepciones"]
      }
    };
    const rows = catalog.pillars.map(function (item) {
      const dimension = snapshot.maturity.dimensions.find(function (entry) { return entry.id === item.dimensionId; });
      return { item: item, dimension: dimension };
    });
    const behind = rows.filter(function (row) { return row.dimension && row.dimension.gap > 0; });
    const named = behind.flatMap(function (row, index) {
      const node = link("#/ficha/" + row.item.id, row.item.id);
      if (index === 0) return [node];
      if (index === behind.length - 1) return [" y ", node];
      return [", ", node];
    });
    return [
      h("h2", {}, "Pilares A–I"),
      h("p", {}, behind.length
        ? named.concat([behind.length === 1 ? " no llega a la meta del catálogo. " : " no llegan a la meta del catálogo. ", "El nivel 5 sigue pendiente de aceptación humana en todos."])
        : "Los nueve pilares cubren la meta del catálogo. El nivel 5 sigue pendiente de aceptación humana."),
      table(["Pilar", "Nivel y objetivo", "Siguiente"], rows.map(function (row) {
        const dimension = row.dimension;
        const item = row.item;
        if (!dimension) return [link("#/ficha/" + item.id, item.id + " " + item.name), "sin regla", "—"];
        return [
          h("div", {}, link("#/ficha/" + item.id, item.id + " " + item.name), h("p", { class: "mb-0 mt-1 text-xs text-muted" }, dimension.nameAtLevel)),
          levelCompare(dimension.level, dimension.target),
          dimension.next ? dimension.next.detail : "Nivel objetivo alcanzado en la regla, sujeto a validación humana."
        ];
      })),
      h("div", { class: "mt-4 grid gap-3" }, rows.map(function (row) {
        const item = row.item;
        const dimension = row.dimension;
        const detail = detailByPillar[item.id] || { achieved: [], outOfScope: [], remaining: [], minimum: [], practices: [], replication: [] };
        const controls = (item.controlIds || []).map(function (id) {
          return catalog.controls.find(function (control) { return control.id === id; }) || { id: id, estado: "SIN FICHA" };
        });
        return h("article", { class: cardClass, id: "pilar-" + item.id },
          h("div", { class: "flex flex-wrap items-center justify-between gap-2" },
            h("h3", { class: "m-0" }, link("#/ficha/" + item.id, item.id + " · " + item.name)),
            dimension ? pill(dimension.gap > 0 ? "Falta " + dimension.gap : "Meta cubierta") : ""
          ),
          h("p", { class: "mb-0 mt-2" }, item.objetivo),
          dimension ? h("div", { class: "mt-3" }, levelCompare(dimension.level, dimension.target)) : "",
          dimension ? h("p", { class: "mb-0 mt-2 text-sm text-muted" }, "Nivel ", String(dimension.level), " · meta ", String(dimension.target), ". ", dimension.limitation) : "",
          dimension && dimension.next ? h("p", { class: "mb-0 mt-2 text-sm" }, "Siguiente: ", linkedText(dimension.next.detail)) : "",
          h("div", { class: "mt-4 grid gap-3 md:grid-cols-3" },
            h("section", { class: "rounded-lg border border-emerald-200 bg-emerald-50/60 p-3 dark:border-emerald-900 dark:bg-emerald-950/30" }, h("h4", { class: "m-0 text-sm font-semibold" }, "Logrado / verificado"), list(detail.achieved)),
            h("section", { class: "rounded-lg border border-slate-200 bg-slate-50/70 p-3 dark:border-slate-700 dark:bg-slate-900/40" }, h("h4", { class: "m-0 text-sm font-semibold" }, "No considerado"), list(detail.outOfScope)),
            h("section", { class: "rounded-lg border border-amber-200 bg-amber-50/60 p-3 dark:border-amber-900 dark:bg-amber-950/30" }, h("h4", { class: "m-0 text-sm font-semibold" }, "Falta para objetivo total"), list(detail.remaining))
          ),
          h("details", { class: "mt-4 rounded-lg border border-line bg-paper p-3 text-sm" },
            h("summary", { class: "cursor-pointer font-semibold" }, "Guía técnica para replicar"),
            h("div", { class: "mt-3 grid gap-4 lg:grid-cols-3" },
              h("section", {}, h("h4", { class: "m-0 text-sm font-semibold" }, "Requisitos mínimos"), list(detail.minimum)),
              h("section", {}, h("h4", { class: "m-0 text-sm font-semibold" }, "Buenas prácticas"), list(detail.practices)),
              h("section", {}, h("h4", { class: "m-0 text-sm font-semibold" }, "Consideraciones de réplica"), list(detail.replication))
            )
          ),
          h("ul", { class: "mb-0 mt-3 list-disc space-y-1 pl-5 text-sm" }, item.brechas.map(function (gap) { return h("li", {}, gap); })),
          h("div", { class: "mt-3 flex flex-wrap gap-2" }, controls.map(function (control) {
            return h("span", { class: "inline-flex items-center gap-2" }, link("#/ficha/" + control.id, control.id), pill(control.estado));
          })),
          h("details", { class: "mt-3 text-sm" },
            h("summary", { class: "cursor-pointer text-muted" }, "Bases, diseño y estándares"),
            h("p", {}, "Bases: ", item.bases),
            h("p", {}, "Diseño: ", item.diseno),
            h("p", {}, "Implementación: ", item.implementacion),
            h("p", {}, "Estándares: ", item.estandares),
            h("p", { class: "mb-0" }, "Recomendación: ", item.recomendacion)
          )
        );
      }))
    ];
  }

  function maturity() {
    const improvementByDimension = {
      "DIM-AUTH": ["Integrar un IdP institucional mediante adaptador OIDC/SAML", "Ejecutar pruebas E2E de fijación, expiración, revocación y recuperación", "Evidencia requerida: corrida reproducible sobre el entorno objetivo y contrato de sesión aprobado."],
      "DIM-AUTHZ": ["Completar proyecciones por sujeto/campo y catálogo de políticas", "Automatizar BOLA/BFLA, grants expirados, revocados y cambios durante la sesión", "Evidencia requerida: pruebas negativas server-side y decisión registrada por solicitud."],
      "DIM-INT": ["Evaluar WebAuthn para operaciones sensibles", "Probar registro, desafío ligado a sesión/acción/recurso, replay y recuperación", "Evidencia requerida: prueba de posesión con autenticador permitido; Ed25519 actual no equivale a WebAuthn."],
      "DIM-FE": ["Activar CSP report-only y luego enforcement con revisión de reportes", "Automatizar revisión de headers, XSS, deep links y ausencia de secretos en almacenamiento web", "Evidencia requerida: reportes de navegador y pruebas E2E en el artefacto servido."],
      "DIM-CRYPTO": ["Implementar adaptador KMS institucional con rotación operativa", "Publicar mediciones reproducibles de cifrado, descifrado, rotación y fallos cerrados", "Evidencia requerida: ciphertext en BD, versión de clave, prueba de integridad y ejecución medida."],
      "DIM-LOGS": ["Conectar colectores autorizados y política de retención", "Repetir revisión de secretos sobre aplicación, Oracle y pipeline de logs", "Evidencia requerida: captura firmada/hashada, configuración evaluada y prueba de redacción."],
      "DIM-AUDIT": ["Aprobar retención, acceso y monitoreo de auditoría", "Probar restauración, pesquisa auditada, append-only y límites frente a DBA", "Evidencia requerida: corrida en Oracle con roles separados y fallo cerrado ante indisponibilidad."],
      "DIM-API": ["Migrar todos los endpoints del modelo al PEP común y mantener el contrato OpenAPI/runtime/inventario en 47/47", "Incorporar pruebas automatizadas de BOLA/BFLA, mass assignment y 401/403 al CI", "Evidencia requerida: diff de contrato, corrida negativa y E2E autenticado sobre el árbol actual."],
      "DIM-PERF": ["Completar la ruta reservada a 25 y 50 sesiones manteniendo controles activos", "Resolver el 503 de grants y agregar CPU, memoria, errores, recuperación y p95 por operación", "Evidencia requerida: script, entorno, muestra, commit, resultados y umbrales explícitos."]
    };
    return [
      h("h2", {}, "Madurez interna"),
      h("p", {}, "Mínimo en dimensiones críticas: ", String(snapshot.maturity.criticalMinimum), " de 5. No se calcula promedio."),
      h("p", {}, "Todos los niveles quedan pendientes de validación humana. El nivel 5 no se otorga con documentación generada por un agente."),
      h("div", { class: cardClass + " mb-4" }, chartHost(maturityChartOption, "Barras de madurez actual y objetivo", "h-[36rem]")),
      table(["Dimensión", "Nivel y objetivo", "Siguiente requisito", "Límite"], snapshot.maturity.dimensions.map(function (item) {
        return [
          h("div", {}, link("#/ficha/" + item.id, item.name), h("p", { class: "mb-0 mt-1 text-xs text-muted" }, item.nameAtLevel)),
          levelCompare(item.level, item.target),
          item.next ? item.next.detail : "Nivel objetivo alcanzado en la regla, sujeto a validación humana.",
          item.limitation
        ];
      })),
      h("h3", { class: "mt-6" }, "Implementaciones que pueden elevar el nivel"),
      h("p", { class: "text-sm text-muted" }, "Son acciones técnicas sugeridas, no aumentos automáticos de madurez. El nivel solo cambia cuando se cumple la regla correspondiente y existe evidencia verificable."),
      h("div", { class: "grid gap-3" }, snapshot.maturity.dimensions.filter(function (item) { return improvementByDimension[item.id]; }).map(function (item) {
        const suggestion = improvementByDimension[item.id];
        return h("article", { class: cardClass },
          h("div", { class: "flex flex-wrap items-center justify-between gap-2" },
            h("h3", { class: "m-0" }, link("#/ficha/" + item.id, item.name)),
            levelCompare(item.level, item.target)
          ),
          h("p", { class: "mb-1 mt-3 text-sm font-semibold" }, "Implementación sugerida: ", suggestion[0]),
          h("p", { class: "mb-1 text-sm" }, "Cómo demostrar el avance: ", suggestion[1]),
          h("p", { class: "mb-0 text-sm text-muted" }, suggestion[2])
        );
      }))
    ];
  }

  function tests() {
    const query = new URLSearchParams(location.hash.split("?")[1] || "");
    const rows = catalog.tests.filter(function (item) {
      const estado = query.get("estado");
      const pilar = query.get("pilar");
      const tipo = query.get("tipo");
      if (estado && item.estado !== estado) return false;
      if (pilar && (item.pillarIds || []).indexOf(pilar) < 0) return false;
      if (tipo && item.tipo !== tipo) return false;
      return true;
    });
    const imported = (catalog.suites || []).find(function (item) { return item.id === "SUITE-SUREFIRE"; });
    const latest = (catalog.suites || []).find(function (item) { return item.id === "SUITE-CORTE-ACTUAL-20261221"; })
      || (catalog.suites || []).find(function (item) { return item.id === "SUITE-ORACLE-AUDIT-20261218"; });
    const narrative = (catalog.suites || []).find(function (item) { return item.id === "SUITE-G7"; });
    return [
      h("h2", {}, "Pruebas"),
      latest ? h("div", { class: "grid gap-3 md:grid-cols-4 mb-4" },
        metricCard({label: "Pruebas ejecutadas", value: latest.tests, definition: "Suite Oracle del corte", href: "#/pruebas"}),
        metricCard({label: "Aprobadas", value: latest.passed, definition: "Casos aprobados", href: "#/pruebas?estado=VERIFICADO"}),
        metricCard({label: "Fallos + errores", value: latest.failed + latest.errors, definition: "Debe permanecer en cero", href: "#/pruebas?estado=FALLIDO"}),
        metricCard({label: "Omitidas", value: latest.omitted, definition: "No se consideran aprobadas", href: "#/pruebas?estado=OMITIDO"})) : null,
      latest ? h("p", { class: "text-sm text-muted" }, "KPI del corte Oracle: ", hora(latest.executedAt), ". No se consideran pruebas no ejecutadas como aprobadas.") : null,
      latest ? h("p", { class: "border border-amber-700 bg-amber-50 p-3 text-sm text-amber-950" }, "Importante: las ", h("strong", {}, String(latest.passed)), " aprobaciones son casos de la suite Oracle y no cambian automáticamente el estado de las fichas SEC. Una SEC solo debe figurar como VERIFICADA cuando existe evidencia individual trazable.") : null,
      h("p", {}, imported
        ? "XML importado: " + imported.tests + " casos, " + imported.passed + " aprobados, " + imported.failed + " fallos, " + imported.errors + " errores y " + imported.skipped + " omitidos. Inicio " + hora(imported.executedAt) + ". Fin " + hora(imported.finishedAt) + ". Salida de Maven: " + imported.mavenExit + ". Esa corrida no cambia el estado de un SEC si el método no lleva su identificador."
        : "Todavía no hay un XML de Surefire importado."),
      h("p", {}, narrative
        ? "La suite narrada de G7 declara " + narrative.passed + " aprobadas y " + narrative.failed + " fallidas. Se conserva junto al XML."
        : ""),
      imported && imported.cases.some(function (item) { return item.status === "skipped"; })
        ? h("p", {}, "Omitidos en el XML: " + imported.cases.filter(function (item) { return item.status === "skipped"; }).map(function (item) { return item.classname + "#" + item.name + (item.detail ? " (" + item.detail + ")" : ""); }).join(", ") + ".")
        : "",
      h("div", { class: cardClass + " mb-4" }, chartHost(testChartOption, "Barras de pruebas por resultado")),
      h("div", { class: filtersClass },
        ["VERIFICADO", "PARCIAL", "NO_EJECUTADO", "FALLIDO", "OMITIDO"].map(function (estado) {
          return chip("#/pruebas?estado=" + estado, estado);
        }),
        chip("#/pruebas", "Quitar filtro")
      ),
      table(["Prueba", "Matriz", "XML", "Tipo", "Esperado"], rows.map(function (item) {
        const xml = item.xml ? item.xml.estado : "SIN_IMPORTAR";
        return [link("#/ficha/" + item.id, item.id), pill(item.estado), pill(xml), item.tipo, item.esperado];
      })),
      h("h3", {}, "Herramientas"),
      table(["Herramienta", "Estado", "Nota"], catalog.toolGaps.map(function (item) {
        return [item.tool, pill(item.estado), item.note];
      }))
    ];
  }

  function asvs() {
    const exact = catalog.requirements.filter(function (item) { return item.identifierPrecision === "exacto"; });
    const chapters = catalog.requirements.filter(function (item) { return item.identifierPrecision !== "exacto"; });
    return [
      h("h2", {}, "OWASP ASVS 5.0.0"),
      h("p", {}, "Cobertura de evaluación de identificadores exactos: ", String(snapshot.coverage.exactRequirements ? snapshot.indicators.find(function (item) { return item.id === "asvs-exact"; }).value : 0), " de ", String(exact.length), ". Cumplimiento evidenciado: ", String(snapshot.indicators.find(function (item) { return item.id === "asvs-met"; }).value), "."),
      h("p", {}, snapshot.coverage.chapterNote, " Referencias de capítulo: ", String(chapters.length), "."),
      h("p", {}, "Cada resultado se limita a un requisito exacto en la PoC. Las referencias por capítulo quedan pendientes de desglosar. El texto normativo está en OWASP ASVS 5.0.0."),
      table(["Requisito", "Resultado", "Controles"], exact.map(function (item) {
        return [link("#/ficha/" + item.id, item.id), pill(item.resultado), item.controlIds.join(", ")];
      })),
      h("h3", {}, "Referencias que no son requisitos exactos"),
      table(["Referencia", "Justificación"], chapters.map(function (item) {
        return [item.id, item.justificacion];
      }))
    ];
  }

  function bandClass(name) {
    if (name === "bajo") return "bg-emerald-50 text-emerald-950 dark:bg-emerald-950 dark:text-emerald-100";
    if (name === "medio") return "bg-amber-50 text-amber-950 dark:bg-amber-950 dark:text-amber-100";
    if (name === "alto") return "bg-red-50 text-red-950 dark:bg-red-950 dark:text-red-100";
    return "bg-red-200 text-red-950 dark:bg-red-900 dark:text-red-50";
  }

  function threats() {
    const threatTests = {
      A01: ["SEC-001", "SEC-013"], A02: ["SEC-014", "SEC-026", "SEC-027"],
      A03: ["SEC-003", "SEC-004", "SEC-005"], A04: ["SEC-008", "SEC-009", "SEC-010", "SEC-011", "SEC-012", "SEC-031"],
      A05: ["SEC-017", "SEC-018"], A06: ["SEC-022", "SEC-023", "SEC-024", "SEC-032"],
      A07: ["SEC-020", "SEC-021", "SEC-022"], A08: ["SEC-019", "SEC-034", "SEC-035"],
      A09: ["SEC-026", "SEC-024"], A10: ["SEC-028"]
    };
    const matrix = snapshot.threatMatrix;
    const placed = new Map();
    matrix.items.forEach(function (item) {
      const key = item.impact + ":" + item.probability;
      if (!placed.has(key)) placed.set(key, []);
      placed.get(key).push(item);
    });
    const header = h("tr", {},
      h("th", { scope: "col", class: "border border-line bg-paper px-2 py-2 text-left text-xs font-medium uppercase tracking-wide text-muted" }, "Impacto \\ probabilidad"),
      [1, 2, 3, 4, 5].map(function (probability) {
        return h("th", { scope: "col", class: "border border-line bg-paper px-2 py-2 text-center text-xs font-medium uppercase tracking-wide text-muted" }, String(probability));
      })
    );
    const body = [5, 4, 3, 2, 1].map(function (impact) {
      return h("tr", {},
        h("th", { scope: "row", class: "border border-line bg-paper px-2 py-2 text-center text-sm font-medium" }, String(impact)),
        [1, 2, 3, 4, 5].map(function (probability) {
          const items = placed.get(impact + ":" + probability) || [];
          const band = items[0] ? items[0].band : "";
          return h("td", { class: "min-w-24 border border-line px-2 py-2 align-top text-sm " + (band ? bandClass(band) : "") },
            items.length
              ? items.map(function (item) { return h("div", {}, link("#/ficha/" + item.id, item.id)); })
              : h("span", { class: "text-muted" }, "—")
          );
        })
      );
    });
    const scoreOf = function (id) {
      return matrix.items.find(function (item) { return item.id === id; });
    };
    return [
      h("h2", {}, "STRIDE"),
      h("p", {}, catalog.threatContext.methodology),
      h("p", {}, catalog.threatContext.matrix, " ", matrix.note),
      h("div", { class: "mb-4 overflow-x-auto rounded-xl border border-line" },
        h("table", { class: "w-full border-collapse bg-card text-left" },
          h("caption", { class: "sr-only" }, "Matriz de impacto por probabilidad"),
          h("thead", {}, header),
          h("tbody", {}, body)
        )
      ),
      h("h3", {}, "Probabilidad"),
      h("ul", { class: "list-disc space-y-1 pl-5 text-sm" }, matrix.probability.map(function (item) {
        return h("li", {}, String(item.value), ". ", item.text);
      })),
      h("h3", {}, "Impacto"),
      h("ul", { class: "list-disc space-y-1 pl-5 text-sm" }, matrix.impact.map(function (item) {
        return h("li", {}, String(item.value), ". ", item.assets.join(", "), ". ", item.text);
      })),
      h("p", {}, "Banda del producto: 1 a 4 bajo, 5 a 9 medio, 10 a 15 alto, 16 a 25 crítico."),
      h("p", {}, "Activos: ", catalog.threatContext.assets.join(", ")),
      h("p", {}, "Fronteras: ", catalog.threatContext.boundaries.join(", ")),
      h("p", { class: cardClass }, "Cumplimiento se evalúa sobre todo el catálogo de la PoC, no solo sobre los casos obligatorios del concurso. Una amenaza con controles probados pero residual, ruta nueva, colector o evidencia pendiente queda PARCIAL."),
      table(["Amenaza", "Estado de cumplimiento", "Estado declarado", "Pruebas", "Evidencias", "Probabilidad", "Impacto", "Banda", "Qué falta"], catalog.threats.map(function (item) {
        const score = scoreOf(item.id);
        return [link("#/ficha/" + item.id, item.id + " " + item.name), pill(score.coverageStatus), item.estado,
          (item.testIds || threatTests[item.id] || []).join(", ") || "SIN PRUEBA", (item.evidenceIds || []).join(", ") || "SIN EVIDENCIA",
          score.probability + ". " + score.probabilityReason, score.impact + ". " + score.impactReason, score.band, score.gap];
      }))
    ];
  }

  function performance() {
    return [
      h("h2", {}, "Rendimiento y resiliencia"),
      h("p", {}, "Condiciones publicadas: Windows 11, Intel Core i7-13620H, 16 procesadores lógicos, 15,67 GiB de RAM, JDK 21.0.13.1+2, Spring Boot 4.0.10, H2 2.4.240, HTTPS de loopback, 1 y 10 sesiones, adjunto de 1.048.576 bytes."),
      h("p", {}, "p50 y p99 quedan en percentiles.csv por lote. No se publica aquí un agregado que el informe no eligió. CPU y heap tienen muestras por lote y no un indicador oficial."),
      h("div", { class: cardClass + " mb-4" }, chartHost(latencyChartOption, "Barras de p95 medido frente al umbral publicado")),
      table(["Medición", "Valor", "Umbral", "Procedencia"], catalog.measurements.map(function (item) {
        const value = item.value == null ? "SIN CIFRA" : item.value + " " + item.unit;
        const threshold = item.threshold == null ? "sin umbral" : item.threshold + " " + item.unit;
        return [link("#/ficha/" + item.id, item.name), value, threshold, pill(item.provenance)];
      })),
      h("h3", {}, "Resiliencia"),
      table(["Componente", "Esperado", "Observado", "Evidencia"], catalog.resilience.map(function (item) {
        return [item.component, item.expected, item.observed, item.evidence || "SIN EVIDENCIA"];
      }))
    ];
  }

  function gates() {
    return [
      h("h2", {}, "Quality gates"),
      h("p", {}, snapshot.verdict.reason),
      h("div", { class: "grid gap-3" }, snapshot.gates.map(function (gate) {
        return h("article", { class: cardClass },
          h("h3", {}, gate.id + " " + gate.name, " ", pill(gate.calculatedStatus)),
          h("p", {}, "Estado escrito en el plan o informe: ", gate.planStatus),
          table(["Criterio", "Obligatorio", "Resultado", "Detalle"], gate.criteria.map(function (item) {
            return [item.text, item.mandatory ? "sí" : "no", pill(item.result), item.detail];
          }), "table-fixed min-w-[960px]"),
          gate.id === "G5" ? link("#/suministro", "Ver alcance, hallazgos y evidencia") : null
        );
      }))
    ];
  }

  function apis() {
    const apiTests = {
      "API-UI": ["SEC-026"], "API-PERFIL": ["SEC-016"], "API-MODELO-PERMISOS": ["SEC-016"],
      "API-MODELO-CAUSAS": ["SEC-002", "SEC-003", "SEC-004", "SEC-005"], "API-MODELO-ALTA": ["SEC-036"],
      "API-MODELO-MODIFICAR": ["SEC-013"], "API-MODELO-DOCUMENTOS": ["SEC-017"],
      "API-MODELO-DESCARGA": ["SEC-006", "SEC-017", "SEC-024"], "API-MODELO-RESERVA": ["SEC-003", "SEC-004"],
      "API-MODELO-LEVANTAR": ["SEC-029"], "API-MODELO-AUTORIZAR": ["SEC-008", "SEC-011", "SEC-012"],
      "API-MODELO-REVOCAR": ["SEC-010", "SEC-031"], "API-MODELO-SIMULAR": ["SEC-020"],
      "API-MODELO-REGLAS": ["SEC-022"], "API-MODELO-ROL": ["SEC-007", "SEC-029"],
      "API-MODELO-ROL-CIERRE": ["SEC-029"], "API-MODELO-USUARIO": ["SEC-007"],
      "API-MODELO-USUARIO-BAJA": ["SEC-013"], "API-MODELO-CATALOGO-PERMISOS": ["SEC-007"],
      "API-MODELO-ROL-DEFINICION": ["SEC-007"], "API-MODELO-PERMISO": ["SEC-007", "SEC-015"]
    };
    const testsFor = function (item) { return item.testIds.length ? item.testIds : (apiTests[item.id] || []); };
    const gaps = catalog.endpoints.filter(function (item) {
      return !testsFor(item).length || item.gaps.length;
    });
    return [
      h("h2", {}, "Inventario de API"),
      h("p", {}, "El contrato OpenAPI, el runtime y el inventario reportan 47 rutas coincidentes sin errores en la corrida del 2026-12-17. Este portal no ejecuta las API ni convierte ese contraste en autorización verificada."),
      h("div", { class: "grid gap-3 md:grid-cols-3 mb-4" },
        metricCard({label: "Rutas inventariadas", value: catalog.endpoints.length, definition: "Contrato publicado", href: "#/apis"}),
        metricCard({label: "Con prueba asociada", value: catalog.endpoints.filter(function (item) { return testsFor(item).length > 0; }).length, definition: "Asociación visible en esta vista", href: "#/apis"}),
        metricCard({label: "Con hueco declarado", value: gaps.length, definition: "Requieren cierre documental o E2E", href: "#/apis"})),
      h("p", {}, "Rutas con hueco de prueba o de evidencia citada: ", String(gaps.length), " de ", String(catalog.endpoints.length), ". Cada hueco queda visible hasta asociar una prueba real."),
      table(["Ruta", "Auth", "Pruebas", "Huecos"], catalog.endpoints.map(function (item) {
        return [item.method + " " + item.path, item.auth, testsFor(item).join(", ") || "sin prueba", item.gaps.join(" ") || "sin hueco declarado"];
      }))
    ];
  }

  function audit() {
    return [
      h("h2", {}, "Auditoría"),
      h("p", {}, "Correlación de diseño: request ID, decisión, acción, evento y log operacional. Los ejemplos de esta vista son descriptivos y no incluyen valores utilizables."),
      table(["Acción", "Resultado", "Garantía"], catalog.auditEvents.map(function (item) {
        return [item.action, item.result, item.guarantee];
      })),
      h("p", {}, "Retención propuesta de 30 días o hasta el cierre del ejercicio, todavía sin aprobación. La referencia de dispositivo es un fixture de servidor.")
    ];
  }

  function crypto() {
    const data = catalog.crypto;
    const execution = data.execution;
    const progressTable = function (rows) {
      return table(["ID", "Actividad", "Estado", "Evidencia o condición pendiente"],
        rows.map(function (row) { return [row.id, row.name, row.status, row.detail]; }));
    };
    return [
      h("h2", {}, "Criptografía"),
      h("ol", {}, data.steps.map(function (step) {
        return h("li", { class: cardClass }, h("strong", {}, step.title), h("p", {}, step.text));
      })),
      h("p", {}, "Cubre: ", data.covers.join("; ")),
      h("p", {}, "Fuera de alcance: ", data.outOfScope.join("; ")),
      refs(data.tests),
      h("h3", {}, "Cifrado y recuperación con Oracle y OpenBao"),
      ...(execution?.hardening ? [
        h("p", {}, "Actualización de evidencia ", hora(execution.hardening.utc)),
        table(["Control operativo", "Estado"], [
          ["Activación", execution.hardening.activation],
          ["Identidad", execution.hardening.identity],
          ["Último respaldo verificado", execution.hardening.lastVerifiedBackup],
          ["Última restauración exitosa", execution.hardening.lastSuccessfulRestore],
          ["Rewrap", execution.hardening.rewrap]
        ])
      ] : []),
      ...(data.hardening ? [
        h("details", { open: true }, h("summary", {}, "Madurez del corte Transit"),
          h("p", {}, "0 ausente · 1 diseñado · 2 implementado · 3 verificado · 4 operacional y medible · 5 validado mediante recuperación"),
          table(["Control", "Nivel", "Fecha de evaluación", "Prueba y evidencia", "Riesgo y acción pendiente"],
            data.hardening.map(function (item) {
              return [item.name, String(item.level), item.date, item.evidence, item.pending];
            })))
      ] : []),
      ...(data.metrics ? [
        h("details", {}, h("summary", {}, "Mediciones Transit de la captura JFR"),
          h("p", {}, "Ventana ", hora(data.metrics.fromUtc), " a ", hora(data.metrics.toUtc)),
          table(["Estado observado", "Valor"], [
            ["Salud OpenBao", data.metrics.health ?? "Sin muestra"],
            ["Backoff", data.metrics.backoff == null ? "Sin muestra" : data.metrics.backoff ? "Activo" : "Inactivo"],
            ["Versión KEK observada", String(data.metrics.observedVersion ?? "Sin muestra")],
            ["Versión KEK aprobada observada", String(data.metrics.approvedVersion ?? "Sin muestra")]
          ]),
          table(["Componente", "Operación", "Total", "p50 (ms)", "p95 (ms)", "Resultados"], data.metrics.operations.map(function (item) {
            return [item.domain, item.operation, String(item.count), String(item.p50Ms), String(item.p95Ms),
              Object.entries(item.results).map(function ([result, count]) { return result + " (" + count + ")"; }).join(", ")];
          })))
      ] : []),
      ...(execution ? [
        h("p", {}, execution.decision, " · ", hora(execution.utc)),
        h("p", {}, "La autorización por causa precede al descifrado. Una escritura protegida exige una versión de KEK con recuperación aprobada."),
        progressTable(execution.gates || []),
        h("details", {}, h("summary", {}, "Ejecución por tarea"), progressTable(execution.tasks)),
        h("details", {}, h("summary", {}, "Pruebas E01–E28"), progressTable(execution.tests)),
        h("details", {}, h("summary", {}, "Recuperación, métricas y riesgos"), list(execution.observations || []))
      ] : [h("p", {}, "Sin índice de evidencia criptográfica disponible.")])
    ];
  }

  function supply() {
    const scope = catalog.supplyScope;
    const result = scope.result;
    if (!result) return [
      h("h2", {}, "Cadena de suministro"),
      h("p", {}, "Sin reporte de ejecución de G5 disponible."),
      refs(["G5", "T11", "ADR-012"])
    ];
    const groups = [
      ["Bloqueantes dentro del alcance", result.blocking],
      ["Fuera del alcance, no bloqueantes", result.auxiliary],
      ["Riesgos residuales", result.residual],
      ["Pendientes de clasificación", result.pending]
    ];
    const domainName = function (finding) {
      return (finding.domain || "").split(", ").map(function (id) {
        return scope.domains.find(function (domain) { return domain.id === id; })?.name || id;
      }).join(", ");
    };
    return [
      h("h2", {}, "Cadena de suministro"),
      h("p", {}, "Evaluación local de G5 ", pill(result.status), " ", hora(result.utc)),
      refs(["G5", "T11", "ADR-012", "EV-G5-ALCANCE"]),
      h("p", { class: "technical" }, "JAR SHA-256 ", result.jarSha256),
      h("h3", {}, "Dominios de evaluación"),
      table(["Dominio", "Evidencia"], scope.domains.map(function (domain) {
        return [link(domain.href, domain.name), domain.evidence];
      })),
      ...groups.map(function ([label, findings]) {
        return h("details", { class: cardClass, open: findings.length > 0 && findings.length <= 10 ? true : null },
          h("summary", {}, label + " (" + String(findings.length) + ")"),
          findings.length ? table(["Aviso", "Componente", "Severidad", "Dominio", "Detalle"], findings.map(function (finding) {
            const advisory = entities.has(finding.id) ? link("#/ficha/" + finding.id, finding.id) : finding.id;
            return [advisory, [finding.component, finding.version].filter(Boolean).join(" "), finding.severity, domainName(finding), finding.reason];
          })) : h("p", {}, "Sin hallazgos en esta categoría.")
        );
      }),
      h("p", {}, "La ejecución remota con el criterio actualizado queda pendiente para la publicación."),
      h("p", {}, "Antecedente de Guava ", link("#/ficha/GHSA-xxph-c9ww-hj94", "GHSA-xxph-c9ww-hj94"), ". Maven 3.10.3 usa Guava 33.8.0-jre, fuera del rango afectado."),
      h("h3", {}, "Inventario de dependencias"),
      table(["Componente", "Versión", "Vulnerabilidades", "Licencia"], catalog.dependencies.map(function (item) {
        return [item.name, item.version, item.vulnerabilities, item.license];
      }))
    ];
  }

  function decisions() {
    return [
      h("h2", {}, "Decisiones"),
      h("p", {}, "Ninguna decisión de esta lista consta como aprobación institucional. ADR-OBS-001 es una propuesta del observatorio."),
      table(["ID", "Estado", "Aprobación", "Decisión"], catalog.decisions.map(function (item) {
        return [link("#/ficha/" + item.id, item.id), item.estado, item.aprobacion, item.decision];
      }))
    ];
  }

  function trace() {
    return [
      h("h2", {}, "Trazabilidad"),
      h("p", {}, "Escribe un identificador y recorre las relaciones en ambos sentidos."),
      h("form", { onsubmit: function (event) {
        event.preventDefault();
        location.hash = "#/trazabilidad/" + encodeURIComponent(event.target.elements.id.value.trim());
      } },
        h("label", { for: "trace-id" }, "Identificador"),
        h("input", { id: "trace-id", name: "id" }),
        h("button", { type: "submit" }, "Ver relaciones")
      ),
      traceResult(decodeURIComponent(location.hash.split("/")[2] || ""))
    ];
  }

  function traceResult(id) {
    if (!id) return h("p", {}, "Controles sin prueba o sin evidencia: ", snapshot.orphans.join(", ") || "ninguno");
    const links = snapshot.graph[id] || [];
    return h("article", { class: cardClass },
      h("h3", {}, id),
      links.length ? h("ul", {}, links.map(function (item) {
        return h("li", {}, item.relation, " ", link("#/trazabilidad/" + encodeURIComponent(item.to), item.to));
      })) : h("p", {}, "Sin relaciones registradas.")
    );
  }

  function evidenceView() {
    const executed = catalog.evidence.filter(function (item) { return item.provenance === "ejecutado"; });
    const current = catalog.evidence.filter(function (item) { return item.vigencia === "CORTE_ACTUAL" || item.vigencia === "CORTE_ACTUAL_PARCIAL"; });
    const pending = catalog.evidence.filter(function (item) { return item.vigencia === "NO_CALCULABLE" || item.provenance === "declarado"; });
    return [
      h("h2", {}, "Evidencias"),
      h("div", { class: "grid gap-3 md:grid-cols-3 mb-4" },
        metricCard({label: "Evidencias ejecutadas", value: executed.length, definition: "Con procedencia de ejecución", href: "#/evidencias"}),
        metricCard({label: "Del corte actual", value: current.length, definition: "Vigencia actual o parcial", href: "#/evidencias"}),
        metricCard({label: "Pendientes o declaradas", value: pending.length, definition: "No equivalen a verificación", href: "#/evidencias"})),
      h("p", {}, "KPI de evidencia: ejecutada no equivale a aprobada. La vigencia frente al árbol actual sigue condicionada por hash, fecha, entorno y aceptación humana."),
      table(["Evidencia", "Hora UTC-3", "Resultado", "Vigencia", "Ruta"], catalog.evidence.map(function (item) {
        return [link("#/ficha/" + item.id, item.id), hora(item.executedAt), item.result, item.vigencia, item.path];
      }))
    ];
  }

  function history() {
    const runs = snapshot.history || [];
    return [
      h("h2", {}, "Historial"),
      h("p", {}, runs.length < 2
        ? "No hay serie comparable. Un archivo suelto o la ausencia de archivos no es un valor cero ni una tendencia."
        : "Comparación entre regeneraciones del portal. Regenerar no vuelve a lanzar Maven."),
      table(["Generación", "Tipo", "Veredicto"], runs.map(function (item) {
        return [hora(item.generatedAt), item.kind, item.verdict];
      }))
    ];
  }

  function figuras() {
    const items = catalog.figures || [];
    return [
      h("h2", {}, "Figuras"),
      h("p", {}, "Dibujos de la carpeta imagenes. No son una medición ni una evidencia de ejecución."),
      h("div", { class: "grid gap-6" }, items.map(function (item) {
        return h("figure", { class: cardClass },
          h("h3", {}, item.title),
          h("p", { class: "text-sm text-muted" }, item.role),
          h("img", {
            src: item.file.split("/").map(encodeURIComponent).join("/"),
            alt: item.title,
            class: "mt-3 w-full rounded-lg bg-zinc-900 p-4"
          })
        );
      }))
    ];
  }

  function sources() {
    return [
      h("h2", {}, "Fuentes"),
      table(["Ruta", "Papel"], catalog.sources.map(function (item) {
        return [item.path, item.role];
      })),
      h("h3", {}, "Rutas vistas y no citadas"),
      h("p", {}, (snapshot.discoveries.unlisted || []).length
        ? "Hay " + snapshot.discoveries.unlisted.length + " rutas no citadas. Ejecuta observatory:update para refrescar esta lista. No se leyó su contenido."
        : "Sin barrido de esta sesión. observatory:update enumera rutas y no ejecuta pruebas.")
    ];
  }

  function agents() {
    return [
      h("h2", {}, "Registro de IA"),
      h("div", {}, catalog.agents.map(function (item) {
        return h("article", { class: cardClass },
          h("h3", {}, item.agent),
          h("p", {}, item.date, " · ", item.objective),
          h("p", {}, "Archivos: ", item.files.join(", ")),
          h("p", {}, "Decisiones propuestas: ", item.decisionsProposed.join(", ")),
          h("p", {}, "Resultado: ", item.results),
          h("p", {}, "Pendiente: ", item.pendingValidation.join(" "))
        );
      }))
    ];
  }

  function fieldText(value) {
    if (Array.isArray(value)) return value.map(fieldText).join("; ");
    if (value && typeof value === "object") {
      if (value.level != null && value.detail) return "Nivel " + value.level + ": " + value.detail;
      return JSON.stringify(value);
    }
    return String(value);
  }

  function ficha(id) {
    const item = entities.get(id) || catalog.inconsistencies.find(function (entry) { return entry.id === id; });
    if (!item) return [h("p", {}, "No hay ficha para ", id)];
    const rows = Object.keys(item).filter(function (key) { return key !== "place"; }).map(function (key) {
      return [key, hora(fieldText(item[key]))];
    });
    const score = (snapshot.threatMatrix.items || []).find(function (entry) { return entry.id === id; });
    return [
      h("h2", {}, id),
      h("p", { class: "technical" }, "Ficha literal del catálogo o del cálculo."),
      table(["Campo", "Valor"], rows),
      score ? h("h3", {}, "Colocación por la regla") : "",
      score ? h("p", {}, score.probabilityReason, " ", score.impactReason) : "",
      score ? table(["Probabilidad", "Impacto", "Producto", "Banda"], [[String(score.probability), String(score.impact), String(score.product), score.band]]) : ""
    ];
  }

  function presentation() {
    document.body.classList.add("presenting");
    const slides = catalog.presentation;
    const guide = {
      S01: ["Abrir Inicio y leer el veredicto del snapshot.", "Separar estado de la PoC, cumplimiento del concurso y aceptación humana.", "#/"],
      S02: ["Abrir el recorrido de demostración en Casos de uso.", "UC-01 a UC-07 están verificados. Las flechas avanzan un caso.", "#/casos?modo=presentacion"],
      S03: ["Abrir Arquitectura y seleccionar la vista de seguridad.", "PEP/PDP, frontera de datos reservados y dependencias externas propuestas.", "#/arquitectura?vista=security"],
      S04: ["Abrir Pilares y seleccionar A–I.", "El cliente no es autoridad; la decisión se toma por solicitud en servidor.", "#/pilares"],
      S05: ["Ejecutar o mostrar UC-06: grant temporal, expiración y revocación.", "Una decisión autorizada no queda cacheada para saltarse cambios posteriores.", "#/casos"],
      S06: ["Mostrar UC-03 y la ficha de cifrado.", "BD observa ciphertext; integridad o clave indisponible bloquea entrega.", "#/criptografia"],
      S07: ["Abrir Auditoría y mostrar pesquisa restringida.", "El evento crítico debe persistir antes de liberar contenido reservado.", "#/auditoria"],
      S08: ["Abrir el recorrido de demostración en Casos de uso.", "Cada ficha muestra objetivo, flujo y criterio. El cierre lista UC-08 a UC-19.", "#/casos?modo=presentacion"],
      S09: ["Abrir Evidencias y una ficha vinculada.", "La evidencia necesita comando, fecha, entorno, versión y alcance.", "#/evidencias"],
      S10: ["Abrir Rendimiento y mostrar G7.", "G7 cubre 1 y 10 sesiones; hay capacidad pública a 25/50, pero la ruta reservada falló con 503. El cifrado local tiene p95 propio; no es la medición del pool.", "#/rendimiento"],
      S11: ["Abrir Madurez y una dimensión crítica.", "Las acciones sugeridas no elevan el nivel sin prueba ejecutada.", "#/madurez"],
      S12: ["Abrir Riesgos y revisar bloqueos abiertos.", "No ocultar fallos por ausencia de ejecución ni convertir un gate no evaluado en aprobación.", "#/amenazas"],
      S13: ["Abrir Pilares o Suministro.", "IdP, KMS, G5 ampliado, CI/CD, SBOM verificable y mediciones faltantes son evolución.", "#/suministro"],
      S14: ["Volver al Inicio y cerrar con el veredicto.", "La decisión de aceptación corresponde al equipo humano.", "#/dictamen"]
      ,S15: ["Mostrar la tabla por flujo.", "La cookie viaja automáticamente; CSRF y las pruebas adicionales se agregan según la operación.", "#/arquitectura?vista=security"]
    };
    const technical = {
      S01: { mecanicas: ["Vertical slice", "Evidencia por control", "Datos sintéticos"], conceptos: ["Confianza cero", "Mínimo privilegio", "Trazabilidad"], estrategias: ["Defensa en profundidad: varias capas protegen y evidencian el acceso", "Cortes pequeños: cambios acotados con código, prueba y evidencia", "Riesgo explícito: separar controles implementados de pendientes y limitaciones"], tecnicas: ["UC-01 a UC-07", "Matriz control-prueba", "Gates de calidad"] },
      S02: { mecanicas: ["Consulta pública", "Reserva/sensibilidad", "Pesquisa"], conceptos: ["Caso de uso", "Actor y recurso", "Resultado auditable"], estrategias: ["Flujo positivo + denegación", "Revalidación", "Fixtures sintéticos"], tecnicas: ["401/403", "TTL de grants", "Filtros de auditoría"] },
      S03: { mecanicas: ["Frontend Angular", "API Spring Boot", "Persistencia Oracle aislada"], conceptos: ["Frontera de confianza", "Monolito modular", "Cifrado en reposo"], estrategias: ["Servidor como autoridad", "Separación de canales: cada canal cumple una función y no suplanta a otro", "Dependencias justificadas: cada componente externo tiene propósito y límite"], tecnicas: ["Cookie HttpOnly", "DTO mínimo", "Oracle aislado"], pendientes: ["Autorización end-to-end integrada: validar identidad, permiso y recurso hasta la operación final", "KMS institucional"] },
      S04: { mecanicas: ["Evaluación por request", "Deny by default", "Contexto de causa"], conceptos: ["Sujeto: quién pide", "Acción: qué quiere hacer", "Recurso: sobre qué lo quiere hacer", "Permiso efectivo", "Confianza cero"], estrategias: ["No confiar en el cliente", "Menor privilegio", "Atributos server-side: el servidor toma los datos para decidir"], tecnicas: ["Protección BOLA", "Protección IDOR"] },
      S05: { mecanicas: ["Concesión", "Expiración", "Revocación", "Validación CSRF"], conceptos: ["Grant temporal", "Delegación", "Separación de funciones", "CSRF: petición falsa con una sesión válida"], estrategias: ["Reevaluar siempre", "No cachear autorización", "Sin auto-otorgamiento: el usuario no puede darse permisos", "Exigir prueba CSRF en mutaciones del navegador"], tecnicas: ["TTL", "Motivo/ticket", "Scope por causa y recurso", "Protección IDOR/BOLA", "Cookie + token CSRF"] },
      S06: { mecanicas: ["Envoltorio de DEK", "Descifrado autorizado", "Fallo cerrado"], conceptos: ["Confidencialidad", "Integridad autenticada", "Custodia de claves"], estrategias: ["Ciphertext en BD", "Claves fuera del código", "Separar dato y clave"], tecnicas: ["AES-GCM", "AAD", "KEK/DEK", "Rotación"] },
      S07: { mecanicas: ["Evento antes de entrega", "Append-only", "Pesquisa restringida"], conceptos: ["No repudio operativo", "Cadena de custodia", "Correlación"], estrategias: ["Auditar éxito y denegación", "Separar logs", "Registrar contexto"], tecnicas: ["Request ID", "UTC/IP/UA", "Catálogo de eventos"] },
      S08: { mecanicas: ["Precondición", "Flujo principal", "Flujo alterno"], conceptos: ["Aceptación verificable", "Abuso controlado", "Recurso protegido"], estrategias: ["Probar positivo y negativo", "Demostrar ataque", "Recorrer por riesgo"], tecnicas: ["SEC-001–SEC-035", "IDOR", "Replay", "Deep link"] },
      S09: { mecanicas: ["Importar reportes", "Conservar procedencia", "Enlazar evidencia"], conceptos: ["Reproducibilidad", "Estado verificable", "Confianza de fuente"], estrategias: ["No fabricar cifras", "Separar histórico/vigente", "Trazabilidad bidireccional"], tecnicas: ["Surefire", "SBOM", "Manifiesto de ejecución", "Hash/commit"] },
      S10: { mecanicas: ["Medir p95", "Comparar concurrencia", "Observar coste"], conceptos: ["Rendimiento proporcional", "Presupuesto de latencia", "Resiliencia"], estrategias: ["Controles siempre activos", "Medir antes de optimizar", "No degradar authz"], tecnicas: ["1/10 sesiones", "25/50 como ampliación", "AES-GCM 1 MiB"] },
      S11: { mecanicas: ["Nivel acumulativo", "Mínimo crítico", "Objetivo por dimensión"], conceptos: ["Madurez", "Brecha", "Mejora continua"], estrategias: ["No promediar riesgos críticos", "Subir con evidencia", "Aceptar límites"], tecnicas: ["Niveles 0–5", "Gates G1–G8", "Indicadores calculados"] },
      S12: { mecanicas: ["Registrar hallazgo", "Asignar impacto", "Definir remediación"], conceptos: ["Riesgo residual", "Limitación", "Bloqueo"], estrategias: ["Transparencia", "Priorizar brechas críticas", "No convertir pendiente en verde"], tecnicas: ["SEC-2001/2002/2004", "Gates no evaluados", "Registro de inconsistencias"] },
      S13: { mecanicas: ["Revalidar", "Integrar", "Ensayar recuperación"], conceptos: ["Operabilidad", "Evolución segura", "Aceptación humana"], estrategias: ["Cerrar antes de ampliar", "Reducir superficie", "Transferir conocimiento"], tecnicas: ["IdP", "KMS/Transit", "CI/SCA/DAST", "Restore"] },
      S14: { mecanicas: ["Demostrar", "Medir", "Aceptar o condicionar"], conceptos: ["Dictamen", "Confianza", "Responsabilidad humana"], estrategias: ["Cierre honesto", "Fortalezas y brechas", "Siguiente corte ejecutable"], tecnicas: ["Veredicto de gates", "Evidencia enlazada", "Plan de remediación"] },
      S15: { conceptos: ["Cabecera de petición", "Cabecera de respuesta", "Control server-side"], estrategias: ["Aplicar por flujo", "No confiar en el cliente", "Fallo cerrado"], tecnicas: ["Cookie HttpOnly", "CSRF", "Fetch Metadata", "Prueba de posesión"] }
    };
    const glossary = {
      S01: [["PoC", "Prueba de concepto"], ["UC", "Caso de uso"], ["Zero Trust", "Ningún componente se confía por defecto"], ["Gate", "Criterio de salida evaluable"]],
      S02: [["UC", "Use Case / caso de uso"], ["TTL", "Tiempo de vida"], ["403", "Autenticado, pero sin autorización"], ["401", "Sin autenticación válida"]],
      S03: [["PEP", "Policy Enforcement Point: aplica la decisión"], ["PDP", "Policy Decision Point: decide la política"], ["Cifrado en reposo", "Protege los datos almacenados, no solo los que viajan"], ["DTO", "Objeto de transferencia mínimo"], ["API", "Interfaz de programación"]],
      S04: [["PEP", "Policy Enforcement Point: aplica la decisión en el borde del servicio"], ["PDP", "Policy Decision Point: decide permitir o denegar"], ["PIP", "Policy Information Point: aporta identidad y atributos actuales"], ["PAP", "Policy Administration Point: administra permisos y reglas"], ["RBAC", "Acceso basado en roles"], ["ABAC", "Acceso basado en atributos y contexto"], ["BOLA", "Broken Object Level Authorization: acceso a un objeto sin autorización suficiente"], ["IDOR", "Insecure Direct Object Reference: usar un identificador para acceder a un objeto que no corresponde"], ["Deny default", "Denegar si no existe una autorización explícita"]],
      S05: [["Grant", "Concesión temporal de permiso"], ["TTL", "Time To Live / vigencia"], ["Scope", "Alcance de causa, acción o recurso"], ["CSRF", "Falsificación de una petición usando una sesión válida del navegador"], ["Token CSRF", "Valor que el servidor exige en una mutación para comprobar que la petición fue iniciada por la aplicación"], ["Motivo", "Explicación de por qué se entrega el acceso"], ["Ticket", "Referencia de gestión que permite rastrear la solicitud"], ["IDOR", "Identificador usado para intentar acceder a un objeto ajeno"], ["BOLA", "Falta de autorización sobre el objeto solicitado"], ["Auto-otorgamiento", "El usuario no puede asignarse a sí mismo un permiso"], ["Revocación", "Invalidación efectiva antes del vencimiento"]],
      S06: [["AES-GCM", "Cifrado autenticado con AES"], ["AAD", "Datos autenticados asociados al ciphertext"], ["DEK", "Data Encryption Key / clave de datos"], ["KEK", "Key Encryption Key / clave envolvente"], ["Ciphertext", "Resultado cifrado que se guarda en la base y no se lee sin la clave"], ["OpenBao Transit", "Motor de secretos que custodia la KEK y permite generar, desenvolver y reenvolver DEK sin exponer la KEK"], ["Transit", "Nombre del motor porque permite operaciones criptográficas sobre datos sin entregar la clave maestra a la aplicación"]],
      S07: [["UTC", "Tiempo universal coordinado"], ["UA", "User-Agent del cliente"], ["Append-only", "Registro al que no se agregan modificaciones destructivas"], ["Request ID", "Identificador de correlación de la solicitud"]],
      S08: [["SEC", "Identificador del caso de seguridad"], ["Replay", "Reutilización de un desafío o mensaje"], ["Deep link", "Entrada directa a una ruta interna"], ["IDOR", "Acceso directo inseguro a un objeto"]],
      S09: [["SBOM", "Software Bill of Materials / inventario de componentes"], ["SCA", "Análisis de composición de software"], ["SAST", "Análisis estático de código"], ["DAST", "Pruebas dinámicas de seguridad"]],
      S10: [["p95", "Percentil 95 de latencia"], ["G7", "Gate de rendimiento"], ["AES-GCM", "Cifrado autenticado medido"], ["CPU/RAM", "Consumo de procesador y memoria"]],
      S11: [["ASVS", "Estándar de verificación de seguridad de aplicaciones"], ["G1–G8", "Quality gates del Observatorio"], ["Madurez", "Nivel acumulativo de capacidad demostrada"], ["Mínimo crítico", "Menor nivel entre dimensiones críticas"]],
      S12: [["ASVS", "Application Security Verification Standard"], ["Residual", "Riesgo que permanece después de controles"], ["Bloqueado", "No verificable por una dependencia pendiente"], ["SEC-2001", "Identificador de hallazgo de seguridad"]],
      S13: [["IdP", "Identity Provider / proveedor de identidad"], ["KMS", "Key Management System"], ["CI/CD", "Integración y entrega continuas"], ["Restore", "Restauración controlada de una copia"]],
      S14: [["NO APTO", "No se cumplen todos los gates de cierre"], ["Evidencia", "Registro reproducible que respalda una afirmación"], ["Dictamen", "Conclusión condicionada al estado evaluado"], ["Aceptación humana", "Decisión final del equipo responsable"]],
      S15: [["HttpOnly", "La cookie no puede ser leída por JavaScript"], ["CSRF", "Token que protege mutaciones con una sesión válida"], ["Fetch Metadata", "Cabeceras que indican el origen y destino de la petición"], ["X-Device-Proof", "Firma de posesión para contenido sensible"], ["Idempotency-Key", "UUID para evitar duplicar una escritura Transit"], ["CSP", "Limita desde dónde se pueden cargar scripts, estilos, conexiones y marcos"], ["HSTS", "Obliga al navegador a usar HTTPS durante el plazo configurado"], ["X-Content-Type-Options", "Evita que el navegador intente adivinar otro tipo de contenido"], ["X-Frame-Options", "Impide que la aplicación se muestre dentro de un frame ajeno"], ["Referrer-Policy", "No envía la URL de origen como referente"], ["Permissions-Policy", "Deshabilita cámara, micrófono, geolocalización y pagos"], ["Cache-Control / Pragma", "Evita guardar en caché respuestas sensibles"], ["X-Request-ID", "Permite correlacionar la respuesta con la auditoría"]]
    };
    const technicalSections = {
      S01: ["conceptos", "estrategias"], S02: [], S03: ["conceptos", "estrategias", "tecnicas", "pendientes"], S04: ["conceptos", "estrategias", "tecnicas"],
      S05: ["estrategias", "tecnicas"], S06: ["mecanicas", "estrategias", "tecnicas"], S07: ["mecanicas", "estrategias", "tecnicas"],
      S08: ["estrategias", "tecnicas"], S09: ["mecanicas", "estrategias", "tecnicas"], S10: ["estrategias", "tecnicas"],
      S11: ["conceptos", "estrategias", "tecnicas"], S12: ["estrategias", "tecnicas"], S13: ["estrategias", "tecnicas"], S14: ["conceptos", "estrategias"], S15: ["conceptos", "estrategias", "tecnicas"]
    };
    let index = 0;
    const box = h("section", { class: "presentation-stage" });
    const titles = slides.map(function (item) { return item.title; });
    function panelLabel(name) {
      return ({ purpose: "Propósito", verdict: "Veredicto", scope: "Alcance", architecture: "Arquitectura", boundaries: "Frontera", grants: "Autorización", crypto: "Cifrado", audit: "Auditoría", usecases: "Casos", evidence: "Evidencia", performance: "Rendimiento", maturity: "Madurez", risks: "Riesgos", next: "Evolución" })[name] || name;
    }
    function statusFor(slide) {
      if (slide.panels.indexOf("risks") >= 0) return ["Atención", "amber"];
      if (slide.panels.indexOf("verdict") >= 0) return [String(snapshot.verdict.value || "Snapshot"), "teal"];
      return ["En foco", "blue"];
    }
    function draw() {
      const slide = slides[index];
      const status = statusFor(slide);
      box.replaceChildren(
        h("div", { class: "presentation-topline" },
          h("span", { class: "presentation-kicker" }, "UNIJUD · OBSERVATORIO"),
          h("span", { class: "presentation-version", title: "Versión generada del Observatorio" }, "v" + String(snapshot.meta.generatedAt || "sin-versión").replace(/[^0-9]/g, "").slice(0, 12)),
          h("span", { class: "presentation-counter" }, String(index + 1).padStart(2, "0") + " / " + String(slides.length).padStart(2, "0") + " · " + slide.minutes),
          h("span", { class: "presentation-status " + status[1] }, status[0])
        ),
        h("div", { class: "presentation-progress" }, h("span", { style: "width:" + (((index + 1) / slides.length) * 100) + "%" })),
        h("div", { class: "presentation-layout" },
          h("aside", { class: "presentation-rail", "aria-label": "Navegación de láminas" }, slides.map(function (item, itemIndex) {
            return h("button", { type: "button", class: "presentation-thumb" + (itemIndex === index ? " active" : ""), onclick: function () { index = itemIndex; draw(); } },
              h("span", { class: "thumb-number" }, String(itemIndex + 1).padStart(2, "0")), h("span", {}, item.title));
          })),
          h("main", { class: "presentation-content" },
            h("div", { class: "presentation-main" },
            h("div", { class: "presentation-eyebrow" }, (slide.panels || []).map(panelLabel).join("  ·  ")),
            h("h2", { class: "presentation-title" }, slide.title),
            h("p", { class: "presentation-notes" }, slide.notes),
            slide.points ? h("div", { class: "presentation-points" }, slide.points.map(function (point, pointIndex) { return h("div", {}, h("span", {}, String(pointIndex + 1).padStart(2, "0")), h("p", {}, point)); })) : "",
            slide.id === "S02" ? h("section", { class: "usecase-list" }, h("div", { class: "usecase-columns" },
              h("div", { class: "usecase-column mandatory" }, h("h3", {}, "Obligatorios · UC-01 a UC-07"), catalog.useCases.filter(function (item) { return item.obligatorio; }).map(function (item) { return h("div", {}, h("b", {}, item.id), h("span", {}, item.nombre || item.title || item.objetivo || item.name || "Caso registrado")); })),
              h("div", { class: "usecase-column optional" }, h("h3", {}, "Opcionales"), catalog.useCases.filter(function (item) { return !item.obligatorio; }).map(function (item) { return h("div", {}, h("b", {}, item.id), h("span", {}, item.nombre || item.title || item.objetivo || item.name || "Caso registrado")); }))
            )) : "",
            slide.id === "S03" ? h("section", { class: "channel-map" }, h("h3", {}, "Separación de canales"), h("div", { class: "channel-flow" },
              h("div", { class: "channel-node" }, h("b", {}, "Angular"), h("span", {}, "muestra")),
              h("div", { class: "channel-arrow" }, "→"),
              h("div", { class: "channel-node authority" }, h("b", {}, "Spring"), h("span", {}, "valida y decide")),
              h("div", { class: "channel-arrow" }, "→"),
              h("div", { class: "channel-node" }, h("b", {}, "Oracle"), h("span", {}, "guarda")),
              h("div", { class: "channel-node audit" }, h("b", {}, "Auditoría"), h("span", {}, "registra el resultado"))
            )) : "",
            slide.id === "S04" ? h("section", { class: "security-table-map" }, h("h3", {}, "Modelo de datos que soporta la decisión"), h("div", { class: "table-map" },
              h("div", { class: "table-node identity" }, h("b", {}, "IDENTIDAD"), h("span", {}, "usuario · usuario_rol")),
              h("div", { class: "table-arrow" }, "→"),
              h("div", { class: "table-node policy" }, h("b", {}, "POLÍTICA"), h("span", {}, "rol · permiso · rol_permiso")),
              h("div", { class: "table-arrow" }, "→"),
              h("div", { class: "table-node resource" }, h("b", {}, "RECURSO"), h("span", {}, "causa · causa_version")),
              h("div", { class: "table-arrow" }, "→"),
              h("div", { class: "table-node grant" }, h("b", {}, "GRANT"), h("span", {}, "regla_acceso · revocación · vigencia")),
              h("div", { class: "table-arrow" }, "→"),
              h("div", { class: "table-node protected" }, h("b", {}, "PROTECCIÓN"), h("span", {}, "documento_version · ciphertext")),
              h("div", { class: "table-node audit" }, h("b", {}, "AUDITORÍA"), h("span", {}, "audit_event · actor · resultado"))
            )) : "",
            slide.id === "S04" ? h("section", { class: "policy-engine-map" }, h("h3", {}, "Motor de políticas: quién pide, quién decide y qué se consulta"), h("img", { class: "policy-figure policy-figure-large", src: "imagenes/PEP PDP.svg", alt: "Flujo PEP, PDP, PIP, PAP y auditoría", onclick: function (event) { event.currentTarget.classList.toggle("expanded"); document.body.classList.toggle("policy-zoom-open"); } }), h("button", { type: "button", class: "policy-zoom-button", onclick: function () { var image = document.querySelector(".policy-figure-large"); if (image) image.classList.toggle("expanded"); document.body.classList.toggle("policy-zoom-open"); } }, "Ampliar figura"), h("button", { type: "button", class: "policy-close-button", onclick: function () { var image = document.querySelector(".policy-figure-large"); if (image) image.classList.remove("expanded"); document.body.classList.remove("policy-zoom-open"); } }, "Cerrar ampliación")) : "",
            slide.id === "S05" ? h("section", { class: "ttl-table" }, h("h3", {}, "Tabla de TTL y vigencias"), h("div", { class: "ttl-grid" },
              h("div", { class: "ttl-head" }, h("span", {}, "Control"), h("span", {}, "Vigencia"), h("span", {}, "Referencia")),
              h("div", {}, h("span", {}, "Grant del modelo"), h("span", {}, "1 a 1440 minutos en el código"), h("span", {}, "ModeloServicio.autorizar")),
              h("div", {}, h("span", {}, "Regla de acceso"), h("span", {}, "inicio / fin y sin revocación"), h("span", {}, "ModeloRepositorio.reglaVigente")),
              h("div", {}, h("span", {}, "Sesión máxima"), h("span", {}, "8 horas por defecto"), h("span", {}, "SecurityConfiguration")),
              h("div", {}, h("span", {}, "Inactividad"), h("span", {}, "15 minutos por defecto"), h("span", {}, "SecurityConfiguration")),
              h("div", {}, h("span", {}, "Código TOTP"), h("span", {}, "30 segundos por período"), h("span", {}, "Totp.PERIOD_SECONDS"))
            ), h("p", { class: "ttl-note" }, "Nota: la documentación ADR habla de grants de 1 a 30 minutos; el código actual admite hasta 1440. Queda pendiente alinear ambos valores.")) : "",
            slide.id === "S06" ? h("section", { class: "crypto-envelope-map" }, h("h3", {}, "Figura: cifrado envelope en reposo"), h("div", { class: "crypto-flow" },
              h("div", { class: "crypto-node" }, h("b", {}, "Contenido reservado"), h("span", {}, "texto original · ReservadoOperativo.cifrar")),
              h("div", { class: "crypto-arrow" }, "→"),
              h("div", { class: "crypto-node primary" }, h("b", {}, "DEK + AES-GCM"), h("span", {}, "EnvelopeCrypto.encrypt")),
              h("div", { class: "crypto-arrow" }, "→"),
              h("div", { class: "crypto-node" }, h("b", {}, "Base de datos"), h("span", {}, "ciphertext + nonce + DEK envuelta · persistencia")),
              h("div", { class: "crypto-key" }, h("b", {}, "KEK"), h("span", {}, "EnvironmentKeyProvider.wrap · fuera de la base y del código")),
              h("p", { class: "crypto-caption" }, "Lectura autorizada: ReservadoOperativo.abrir → EnvelopeCrypto.decrypt"),
              h("img", { class: "crypto-openbao-figure", src: "imagenes/openbao%20transit/envelope.svg", alt: "Cifrado por envoltura con OpenBao Transit, aplicación y Oracle", onclick: function () { document.body.classList.add("openbao-zoom-open"); } }),
              h("button", { type: "button", class: "openbao-zoom-button", onclick: function () { document.body.classList.add("openbao-zoom-open"); } }, "Ampliar figura OpenBao"),
              h("div", { class: "openbao-modal" }, h("button", { type: "button", class: "openbao-close-button", onclick: function () { document.body.classList.remove("openbao-zoom-open"); } }, "Cerrar ampliación"), h("img", { src: "imagenes/openbao%20transit/envelope.svg", alt: "Cifrado por envoltura ampliado" })),
              h("p", { class: "crypto-caption" }, "Figura complementaria: explica el flujo conceptual; las cajas anteriores muestran los métodos reales y el flujo local de la PoC.")
            )) : "",
            slide.id === "S09" ? h("section", { class: "presentation-results-table" },
              h("h3", {}, "Resumen de pruebas y aprendizaje"),
              h("div", { class: "performance-table evidence-table" },
                h("div", { class: "performance-row performance-head" }, h("span", {}, "Indicador"), h("span", {}, "Resultado"), h("span", {}, "Qué aprendimos")),
                h("div", { class: "performance-row" }, h("span", {}, "Operaciones medidas"), h("span", {}, "640"), h("span", {}, "La medición se puede repetir con controles activos.")),
                h("div", { class: "performance-row" }, h("span", {}, "Carga evaluada"), h("span", {}, "1 y 10 sesiones"), h("span", {}, "La cobertura inicial sirve como línea base; falta ampliar carga.")),
                h("div", { class: "performance-row" }, h("span", {}, "Errores / eventos faltantes"), h("span", {}, "0"), h("span", {}, "La corrida no perdió eventos, dentro del escenario evaluado.")),
                h("div", { class: "performance-row" }, h("span", {}, "Suite vigente"), h("span", {}, "43 pruebas aprobadas"), h("span", {}, "Aun así, implementado no equivale a verificado en todos los escenarios."))
              ),
              h("p", { class: "results-learning" }, "Aprendizaje: los controles críticos se pudieron recorrer y medir; las evidencias históricas, la ampliación de carga y algunos escenarios E2E todavía deben repetirse.")
            ) : "",
            slide.id === "S10" ? h("section", { class: "presentation-results-table" },
              h("h3", {}, "Valores capturados de rendimiento"),
              h("div", { class: "performance-table" },
                h("div", { class: "performance-row performance-head" }, h("span", {}, "Operación"), h("span", {}, "Qué significa"), h("span", {}, "Carga / condición"), h("span", {}, "p95")),
                h("div", { class: "performance-row" }, h("span", {}, "Consulta pública"), h("span", {}, "Lee metadatos no reservados de una causa"), h("span", {}, "1–10 sesiones"), h("span", {}, "2.779–3.772 ms")),
                h("div", { class: "performance-row" }, h("span", {}, "Consulta reservada"), h("span", {}, "Valida permiso, tribunal y acceso a contenido reservado"), h("span", {}, "1–10 sesiones"), h("span", {}, "49.542–240.601 ms")),
                h("div", { class: "performance-row" }, h("span", {}, "Autorización"), h("span", {}, "Reevalúa la política y los grants"), h("span", {}, "corrida optimizada"), h("span", {}, "13,03 ms")),
                h("div", { class: "performance-row" }, h("span", {}, "Auditoría"), h("span", {}, "Registra y consulta eventos de seguridad"), h("span", {}, "corrida optimizada"), h("span", {}, "16,13 ms"))
              ),
              h("p", { class: "results-learning" }, "Son valores de una corrida concreta, con controles activos. Falta ampliar la medición a 25 y 50 sesiones y registrar CPU, memoria y recuperación.")
            ) : "",
            slide.id === "S15" ? h("section", { class: "presentation-results-table headers-table" },
              h("h3", {}, "Cabeceras por flujo"),
              h("div", { class: "performance-table" },
                h("div", { class: "performance-row performance-head" }, h("span", {}, "Cabecera"), h("span", {}, "Dónde se usa"), h("span", {}, "Qué controla"), h("span", {}, "Quién la envía")),
                h("div", { class: "performance-row" }, h("span", {}, "Cookie de sesión"), h("span", {}, "Todas las peticiones autenticadas"), h("span", {}, "Mantiene la sesión opaca; HttpOnly, Secure y SameSite"), h("span", {}, "Navegador")),
                h("div", { class: "performance-row" }, h("span", {}, "Cabecera CSRF dinámica"), h("span", {}, "POST, logout y multipart"), h("span", {}, "Evita falsificación de peticiones"), h("span", {}, "Angular")),
                h("div", { class: "performance-row" }, h("span", {}, "Sec-Fetch-Site / Mode / Dest"), h("span", {}, "GET de contenido reservado y pesquisa"), h("span", {}, "Exige una llamada del mismo origen"), h("span", {}, "Navegador")),
                h("div", { class: "performance-row" }, h("span", {}, "X-Device-Proof"), h("span", {}, "Descarga o entrega sensible"), h("span", {}, "Prueba posesión Ed25519; es de un solo uso"), h("span", {}, "Cliente de prueba")),
                h("div", { class: "performance-row" }, h("span", {}, "Content-Type"), h("span", {}, "JSON o multipart"), h("span", {}, "Indica cómo interpretar el cuerpo"), h("span", {}, "Cliente / navegador")),
                h("div", { class: "performance-row" }, h("span", {}, "Idempotency-Key"), h("span", {}, "POST Transit opcional"), h("span", {}, "Evita repetir una escritura"), h("span", {}, "Cliente Transit")),
              h("div", { class: "performance-row" }, h("span", {}, "X-Request-ID"), h("span", {}, "Respuesta del servidor"), h("span", {}, "Correlaciona la petición con auditoría"), h("span", {}, "Servidor")),
              h("div", { class: "performance-row performance-subhead" }, h("span", {}, "Cabeceras de respuesta"), h("span", {}, "Protecciones del servidor"), h("span", {}, "El navegador aplica estas reglas"), h("span", {}, "Servidor")),
              h("div", { class: "performance-row" }, h("span", {}, "Cache-Control / Pragma"), h("span", {}, "Contenido sensible y tokens"), h("span", {}, "No guardar ni reutilizar respuestas"), h("span", {}, "Servidor")),
              h("div", { class: "performance-row" }, h("span", {}, "Content-Security-Policy"), h("span", {}, "Toda la aplicación"), h("span", {}, "Limita scripts, estilos, conexiones, marcos y objetos"), h("span", {}, "Servidor")),
              h("div", { class: "performance-row" }, h("span", {}, "Strict-Transport-Security"), h("span", {}, "Conexión HTTPS"), h("span", {}, "Obliga HTTPS durante el plazo configurado"), h("span", {}, "Servidor")),
              h("div", { class: "performance-row" }, h("span", {}, "X-Content-Type-Options"), h("span", {}, "Respuestas HTTP"), h("span", {}, "Evita interpretar otro tipo de contenido"), h("span", {}, "Servidor")),
              h("div", { class: "performance-row" }, h("span", {}, "X-Frame-Options"), h("span", {}, "Navegación embebida"), h("span", {}, "Impide mostrar la aplicación dentro de un frame ajeno"), h("span", {}, "Servidor")),
              h("div", { class: "performance-row" }, h("span", {}, "Referrer-Policy"), h("span", {}, "Navegación"), h("span", {}, "No filtra la URL de origen como referente"), h("span", {}, "Servidor")),
              h("div", { class: "performance-row" }, h("span", {}, "Permissions-Policy"), h("span", {}, "Capacidades del navegador"), h("span", {}, "Deshabilita cámara, micrófono, geolocalización y pagos"), h("span", {}, "Servidor"))
              ),
              h("p", { class: "results-learning" }, "La cabecera ayuda al control, pero la decisión final siempre la toma Spring en el servidor.")
            ) : "",
            technical[slide.id] && technicalSections[slide.id] && technicalSections[slide.id].length ? h("div", { class: "presentation-tech-grid" }, technicalSections[slide.id].map(function (key) { return h("section", { class: "tech-section-" + key }, h("h3", {}, key === "pendientes" ? "Pendientes" : key), h("div", { class: "tech-tags" }, technical[slide.id][key].map(function (item) { return h("span", {}, item); }))); })) : "",
            ),
            glossary[slide.id] ? h("section", { class: "presentation-glossary" }, h("h3", {}, "Glosario de esta lámina"), h("div", { class: "glossary-grid" }, glossary[slide.id].map(function (entry) { return h("div", {}, h("b", {}, entry[0]), h("span", {}, entry[1])); }))) : "",
            h("p", { class: "presentation-hint" }, "← → navegar · Enter avanzar · Esc salir · " + titles[index])
          )
        )
      );
      paintIcons(box);
    }
    function onKey(event) {
      if (event.key === "Escape" && document.body.classList.contains("policy-zoom-open")) {
        var image = document.querySelector(".policy-figure-large");
        if (image) image.classList.remove("expanded");
        document.body.classList.remove("policy-zoom-open");
        return;
      }
      if (event.key === "Escape" && document.body.classList.contains("openbao-zoom-open")) {
        document.body.classList.remove("openbao-zoom-open");
        return;
      }
      if (event.key === "ArrowRight") index = Math.min(slides.length - 1, index + 1);
      if (event.key === "ArrowLeft") index = Math.max(0, index - 1);
      if (event.key === "Enter") index = Math.min(slides.length - 1, index + 1);
      if (event.key === "Escape") return close();
      draw();
    }
    function close() {
      document.body.classList.remove("presenting");
      document.removeEventListener("keydown", onKey);
      render();
    }
    document.addEventListener("keydown", onKey);
    draw();
    return [box];
  }

  function stepTrack(section, via) {
    if (section.tracks && section.tracks.length) {
      return section.tracks.find(function (item) { return item.id === via; }) || section.tracks[0];
    }
    return { id: section.id, title: section.title, when: section.when || "", before: section.before || [], steps: section.steps || [] };
  }

  function marcaPermiso(valor) {
    if (valor !== "1") return h("span", { class: "sr-only" }, "sin permiso");
    return h("span", { class: "inline-flex size-7 items-center justify-center rounded-full bg-emerald-600 text-white", title: "Con permiso" },
      h("i", { "data-lucide": "check", class: "size-4", "aria-hidden": "true" }),
      h("span", { class: "sr-only" }, "con permiso")
    );
  }

  function matrizPermisos(section) {
    const params = new URLSearchParams(location.hash.split("?")[1] || "");
    const perfil = params.get("perfil") || "";
    const columnas = section.columns.slice(1);
    const indice = columnas.indexOf(perfil);
    const activo = indice >= 0;
    const visibles = activo ? [section.columns[0], perfil] : section.columns;
    const filas = section.rows.filter(function (fila) {
      return !activo || fila[indice + 1] === "1";
    }).map(function (fila) {
      const celdas = activo ? [fila[0], fila[indice + 1]] : fila;
      return celdas.map(function (celda, posicion) {
        return posicion === 0 ? celda : marcaPermiso(celda);
      });
    });
    const chips = h("div", { class: filtersClass, role: "navigation", "aria-label": "Filtro por perfil" },
      h("a", {
        href: "#/levantamiento",
        class: activo ? chipClass : navOn,
        "aria-current": activo ? null : "true"
      }, "Todos"),
      columnas.map(function (usuario) {
        const on = usuario === perfil;
        return h("a", {
          href: "#/levantamiento?perfil=" + encodeURIComponent(usuario),
          class: on ? navOn : chipClass,
          "aria-current": on ? "true" : null
        }, usuario);
      })
    );
    return h("div", {},
      chips,
      filas.length ? table(visibles, filas) : h("p", { class: "text-sm text-muted" }, "Este perfil no tiene permisos en la matriz.")
    );
  }

  function levantamiento() {
    const via = new URLSearchParams(location.hash.split("?")[1] || "").get("via") || "docker";
    const sections = (catalog.guides || []).slice().sort(function (a, b) { return a.order - b.order; });
    return sections.map(function (section) {
      const tracks = section.tracks || [];
      const track = stepTrack(section, via);
      return h("section", { class: "mb-8", "aria-labelledby": "guia-" + section.id },
        h("p", { class: "mb-1 text-[11px] font-medium uppercase tracking-[0.14em] text-muted" }, section.id),
        h("h2", { id: "guia-" + section.id, class: "mb-1 text-xl font-semibold tracking-tight" }, section.title),
        h("p", { class: "mb-4 mt-0 max-w-3xl text-sm leading-6 text-muted" }, section.summary),
        tracks.length
          ? h("div", { class: filtersClass, role: "navigation", "aria-label": "Vía de " + section.title }, tracks.map(function (item) {
            const on = item.id === track.id;
            return h("a", { href: "#/levantamiento?via=" + item.id, class: on ? navOn : chipClass, "aria-current": on ? "true" : null }, item.title);
          }))
          : null,
        track.when ? h("p", { class: "mb-3 mt-0 text-sm" }, track.when) : null,
        (track.before || []).length
          ? h("ul", { class: "mb-4 list-disc space-y-1 pl-5 text-sm text-muted" }, track.before.map(function (item) { return h("li", {}, item); }))
          : null,
        (section.columns && section.rows)
          ? (section.id === "MATRIZ" ? matrizPermisos(section) : table(section.columns, section.rows))
          : null,
        (section.columns && section.rows) ? null : h("ol", { class: "mb-4 flex list-none flex-wrap gap-2 p-0", "aria-label": "Orden de " + track.title }, track.steps.map(function (step, index) {
          return h("li", { class: "inline-flex items-center gap-2 text-sm" },
            h("span", { class: "grid size-6 place-items-center rounded-full bg-pine text-xs font-medium text-white dark:text-paper" }, String(step.n)),
            step.title,
            index < track.steps.length - 1 ? h("span", { class: "text-muted", "aria-hidden": "true" }, "→") : null
          );
        })),
        (section.columns && section.rows) ? null : h("ol", { class: "m-0 grid list-none gap-3 p-0" }, track.steps.map(function (step) {
          return h("li", { class: cardClass + " grid grid-cols-[2.5rem_1fr] items-start gap-3" },
            h("span", { class: "grid size-10 place-items-center rounded-full bg-pine text-sm font-medium text-white dark:text-paper", "aria-hidden": "true" }, String(step.n)),
            h("div", {},
              h("h3", { class: "m-0 text-base font-medium" }, step.title),
              h("p", { class: "mb-0 mt-1 text-sm leading-6" }, step.action),
              step.command ? h("pre", { class: "mt-3 overflow-x-auto rounded-lg bg-paper px-3 py-2 text-sm" }, h("code", {}, step.command)) : null,
              h("p", { class: "mb-0 mt-2 text-sm leading-6 text-muted" }, step.done)
            )
          );
        }))
      );
    });
  }

  function dictamen() {
    const pack = catalog.externalAudit || {};
    const verdict = pack.dictamen || {};
    const findings = pack.hallazgos || [];
    const maturity = (pack.madurez && pack.madurez.dimensiones) || [];
    const gates = (pack.gates && pack.gates.gates) || [];
    return [
      h("h2", {}, "Dictamen independiente"),
      h("p", {}, verdict.categoria || "Sin dictamen cargado"),
      h("p", {}, verdict.resumen || "La fuente docs/auditoria-seguridad/data no está disponible en este catálogo."),
      h("p", { class: "technical" }, "Confianza: ", verdict.confianza || "sin dato", ". Árbol: ", (verdict.linea_base && verdict.linea_base.commit) || "sin commit", ". UTC: ", hora(verdict.linea_base && verdict.linea_base.utc)),
      h("h3", {}, "Hallazgos"),
      table(["ID", "Severidad", "Estado", "Título"], findings.map(function (item) {
        return [item.id, item.severidad, item.estado, item.titulo];
      })),
      h("h3", {}, "Madurez observada"),
      table(["Dimensión", "Nivel", "Cobertura"], maturity.map(function (item) {
        return [item.dimension, String(item.observada), item.cobertura_evidencia];
      })),
      h("h3", {}, "Gates según esta auditoría"),
      table(["Gate", "Estado auditoría", "Motivo"], gates.map(function (item) {
        return [item.id, item.estado_auditoria, item.motivo];
      })),
      h("p", {}, "El veredicto automático del observatorio no sustituye este dictamen. La ausencia de filas significa que el JSON de auditoría no se cargó.")
    ];
  }

  const views = {
    "": dashboard,
    levantamiento: levantamiento,
    arquitectura: architecture,
    figuras: figuras,
    flujos: flows,
    casos: cases,
    pilares: pillars,
    madurez: maturity,
    pruebas: tests,
    asvs: asvs,
    amenazas: threats,
    rendimiento: performance,
    gates: gates,
    apis: apis,
    auditoria: audit,
    criptografia: crypto,
    suministro: supply,
    decisiones: decisions,
    trazabilidad: trace,
    evidencias: evidenceView,
    historial: history,
    fuentes: sources,
    agentes: agents,
    dictamen: dictamen,
    gobierno: function () {
      return window.renderGobiernoDatos(snapshot, { h: h, pill: pill, cardClass: cardClass, buttonClass: buttonClass, hora: hora });
    },
    ficha: function () { return ficha(decodeURIComponent(location.hash.split("/")[2] || "")); }
  };

  function paintIcons(scope) {
    if (window.lucide && window.lucide.createIcons) window.lucide.createIcons({ root: scope });
  }

  function render() {
    liveCharts.splice(0).forEach(function (chart) { chart.dispose(); });
    if (window.__casoKeys) {
      document.removeEventListener("keydown", window.__casoKeys);
      window.__casoKeys = null;
    }
    document.body.classList.remove("presenting");
    const name = (location.hash.replace("#/", "").split(/[/?]/)[0]) || "";
    const view = views[name] || dashboard;
    const groups = [
      ["Lectura", ["", "levantamiento", "arquitectura", "figuras", "flujos", "casos"]],
      ["Controles", ["pilares", "madurez", "pruebas", "asvs", "amenazas", "rendimiento", "gates"]],
      ["Superficie", ["apis", "auditoria", "criptografia", "suministro"]],
      ["Datos", ["gobierno"]],
      ["Gobierno", ["decisiones", "trazabilidad", "evidencias", "historial", "fuentes", "agentes", "dictamen"]]
    ];
    nav.replaceChildren.apply(nav, groups.map(function (group) {
      return h("div", { class: "mb-4" },
        h("p", { class: "mb-1 px-2.5 text-[11px] font-medium uppercase tracking-[0.14em] text-muted" }, group[0]),
        group[1].map(function (id) {
          const route = routes.find(function (item) { return item[0] === id; });
          const current = name === route[0];
          return h("a", { href: "#/" + route[0], class: current ? navOn : navIdle, "aria-current": current ? "page" : null }, icon(route[2]), route[1]);
        })
      );
    }));
    const nodes = view();
    main.replaceChildren(h("div", {}, nodes));
    paintIcons(nav);
    paintIcons(main);
    if (name !== "") main.focus();
  }

  window.addEventListener("resize", function () {
    liveCharts.forEach(function (chart) { chart.resize(); });
  });

  document.querySelector("#tema").addEventListener("click", function () {
    const next = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
    document.documentElement.setAttribute("data-theme", next);
    localStorage.setItem("unijud-obs-theme", next);
    render();
  });
  document.querySelector("#presentar").addEventListener("click", function () {
    const route = (location.hash.replace("#/", "").split(/[/?]/)[0]) || "";
    if (route === "casos") {
      location.hash = "#/casos?modo=presentacion";
      return;
    }
    main.replaceChildren.apply(main, presentation());
  });
  document.querySelector("#imprimir").addEventListener("click", function () { window.print(); });
  const stored = localStorage.getItem("unijud-obs-theme");
  if (stored) document.documentElement.setAttribute("data-theme", stored);
  else if (window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches) {
    document.documentElement.setAttribute("data-theme", "dark");
  }
  window.addEventListener("hashchange", render);
  paintIcons(document.querySelector("header"));
  render();
}());
