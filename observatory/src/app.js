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
    ["arquitectura", "Arquitectura", "boxes"],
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
    ["agentes", "Registro de IA", "bot"]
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
    const tone = /APROBADO|VERIFICADO|PASS|ok/i.test(text) ? "border-emerald-700 bg-emerald-50 text-emerald-900 dark:border-emerald-300 dark:bg-emerald-950 dark:text-emerald-100"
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
    const groups = ["components", "useCases", "pillars", "controls", "tests", "evidence", "threats", "requirements", "decisions", "endpoints", "auditEvents", "dependencies", "measurements", "flows", "risks", "bases"];
    groups.forEach(function (group) {
      (catalog[group] || []).forEach(function (item) { map.set(item.id, item); });
    });
    snapshot.gates.forEach(function (gate) { map.set(gate.id, gate); });
    snapshot.maturity.dimensions.forEach(function (item) { map.set(item.id, item); });
    return map;
  }

  const entities = entityIndex();

  function refs(ids) {
    return h("p", { class: "flex flex-wrap gap-2" }, (ids || []).map(function (id) {
      return link("#/ficha/" + encodeURIComponent(id), id);
    }));
  }

  function banner() {
    return h("section", { class: "mb-6 flex flex-col gap-5 rounded-2xl border border-line bg-card p-6 shadow-sm lg:flex-row lg:items-end lg:justify-between" },
      h("div", { class: "max-w-3xl" },
        h("p", { class: "m-0 text-[11px] font-medium uppercase tracking-[0.14em] text-muted" }, "Instantánea ", hora(snapshot.meta.generatedAt), " UTC-3 · ", snapshot.meta.revision.label),
        h("h2", { class: "mb-2 mt-2 text-3xl font-semibold tracking-tight" }, "Estado de la PoC"),
        h("p", { class: "m-0 text-sm text-ink" }, snapshot.meta.phase),
        h("p", { class: "mb-0 mt-3 text-sm text-muted" }, hora(snapshot.meta.note)),
        h("p", { class: "mb-0 mt-2 text-xs text-muted" }, snapshot.meta.regeneration, " ", snapshot.meta.model)
      ),
      h("div", { class: "min-w-56 rounded-xl border border-line bg-paper px-4 py-3" },
        h("p", { class: "m-0 text-[11px] font-medium uppercase tracking-[0.14em] text-muted" }, "Veredicto"),
        h("p", { class: "my-2" }, pill(snapshot.verdict.value)),
        h("p", { class: "m-0 text-sm text-muted" }, snapshot.verdict.reason)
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
    const featuredIds = ["uc-verified", "tests-verified", "tests-not-run", "gates-approved", "gates-failed", "maturity-min"];
    const featured = featuredIds.map(function (id) {
      return snapshot.indicators.find(function (item) { return item.id === id; });
    }).filter(Boolean);
    const rest = snapshot.indicators.filter(function (item) { return featuredIds.indexOf(item.id) < 0; });
    return [
      banner(),
      h("section", { class: "mb-6 grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-3" }, featured.map(metricCard)),
      h("section", { class: "mb-6 grid grid-cols-1 gap-3 xl:grid-cols-2" },
        h("article", { class: cardClass },
          h("h2", { class: "mb-1 text-base" }, "Pruebas del catálogo"),
          h("p", { class: "mb-2 mt-0 text-sm text-muted" }, "Recuento del catálogo. Cero fallidas no cubre herramientas sin reporte."),
          chartHost(testChartOption, "Barras de pruebas por resultado", "h-72")
        ),
        h("article", { class: cardClass },
          h("h2", { class: "mb-1 text-base" }, "Quality gates"),
          h("p", { class: "mb-2 mt-0 text-sm text-muted" }, "Estado calculado. Un gate no aprobado deja el veredicto en no apto."),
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

  function table(headers, rows) {
    return h("div", { class: "overflow-x-auto rounded-xl border border-line" },
      h("table", { class: "w-full border-collapse bg-card text-left text-sm [&_tr:last-child_td]:border-b-0" },
        h("caption", { class: "sr-only" }, headers[0]),
        h("thead", {}, h("tr", {}, headers.map(function (header) { return h("th", { scope: "col", class: "border-b border-line bg-paper px-3 py-2.5 text-xs font-medium uppercase tracking-wide text-muted" }, header); }))),
        h("tbody", {}, rows.map(function (row) {
          return h("tr", { class: "hover:bg-paper/70" }, row.map(function (cell) { return h("td", { class: "border-b border-line px-3 py-2.5 align-top" }, cell); }));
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
    return [
      h("h2", {}, "Casos de uso"),
      h("p", {}, "Un caso inferido no cierra el gate, aunque sus pruebas citadas estén narradas."),
      table(["Caso", "Estado", "Procedencia", "Criterio"], catalog.useCases.map(function (item) {
        return [link("#/ficha/" + item.id, item.id + " " + item.nombre), pill(item.estado), pill(item.provenance), item.criterios];
      }))
    ];
  }

  function pillars() {
    return [
      h("h2", {}, "Pilares A–I"),
      h("div", {}, catalog.pillars.map(function (item) {
        const dimension = snapshot.maturity.dimensions.find(function (entry) { return entry.id === item.dimensionId; });
        return h("article", { class: cardClass },
          h("h3", {}, item.id + " · " + item.name),
          dimension ? pill("Madurez " + dimension.level + " " + dimension.nameAtLevel) : "",
          h("p", {}, item.objetivo),
          h("p", {}, "Bases: ", item.bases),
          h("p", {}, "Diseño: ", item.diseno),
          h("p", {}, "Implementación: ", item.implementacion),
          h("p", {}, "Estándares: ", item.estandares),
          h("p", {}, "Brechas: ", item.brechas.join("; ")),
          h("p", {}, "Recomendación: ", item.recomendacion),
          refs(item.controlIds)
        );
      }))
    ];
  }

  function maturity() {
    return [
      h("h2", {}, "Madurez interna"),
      h("p", {}, "Mínimo en dimensiones críticas: ", String(snapshot.maturity.criticalMinimum), " de 5. No se calcula promedio."),
      h("p", {}, "Todos los niveles quedan pendientes de validación humana. El nivel 5 no se otorga con documentación generada por un agente."),
      h("div", { class: cardClass + " mb-4" }, chartHost(maturityChartOption, "Barras de madurez actual y objetivo", "h-[36rem]")),
      table(["Dimensión", "Nivel", "Objetivo", "Siguiente requisito", "Límite"], snapshot.maturity.dimensions.map(function (item) {
        return [
          link("#/ficha/" + item.id, item.name),
          item.level + " " + item.nameAtLevel,
          String(item.target),
          item.next ? item.next.detail : "Nivel objetivo alcanzado en la regla, sujeto a validación humana.",
          item.limitation
        ];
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
    const narrative = (catalog.suites || []).find(function (item) { return item.id === "SUITE-G7"; });
    return [
      h("h2", {}, "Pruebas"),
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
      h("p", {}, "No se declara ASVS nivel 2 ni 3. El texto oficial de cada requisito no fue transcrito."),
      table(["Requisito", "Resultado", "Controles"], exact.map(function (item) {
        return [link("#/ficha/" + item.id, item.id), pill(item.resultado), item.controlIds.join(", ")];
      })),
      h("h3", {}, "Referencias que no son requisitos exactos"),
      table(["Referencia", "Justificación"], chapters.map(function (item) {
        return [item.id, item.justificacion];
      }))
    ];
  }

  function threats() {
    const cells = [];
    for (let index = 0; index < 25; index += 1) cells.push(h("span", { class: "grid min-h-10 place-items-center rounded border border-dashed border-line text-sm text-muted" }, "—"));
    return [
      h("h2", {}, "STRIDE"),
      h("p", {}, catalog.threatContext.methodology),
      h("p", {}, catalog.threatContext.matrix),
      h("div", { class: "mb-4 grid max-w-xl grid-cols-5 gap-1", role: "img", "aria-label": "Matriz 5 por 5 sin valores estimados" }, cells),
      h("p", {}, "Activos: ", catalog.threatContext.assets.join(", ")),
      h("p", {}, "Fronteras: ", catalog.threatContext.boundaries.join(", ")),
      table(["Amenaza", "Estado", "¿Vulnerabilidad confirmada?", "Residual"], catalog.threats.map(function (item) {
        return [link("#/ficha/" + item.id, item.id + " " + item.name), item.estado, item.confirmedVulnerability ? "sí" : "no", item.residual];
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
          }))
        );
      }))
    ];
  }

  function apis() {
    const gaps = catalog.endpoints.filter(function (item) {
      return !item.testIds.length || item.gaps.length;
    });
    return [
      h("h2", {}, "Inventario de API"),
      h("p", {}, "No hay OpenAPI en el árbol. El inventario es el documento manual, contrastado de forma puntual con anotaciones. Este portal no ejecuta las API."),
      h("p", {}, "Rutas con hueco de prueba o de evidencia citada: ", String(gaps.length), " de ", String(catalog.endpoints.length), "."),
      table(["Ruta", "Auth", "Pruebas", "Huecos"], catalog.endpoints.map(function (item) {
        return [item.method + " " + item.path, item.auth, item.testIds.join(", ") || "sin prueba", item.gaps.join(" ") || "sin hueco declarado"];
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
    return [
      h("h2", {}, "Criptografía"),
      h("ol", {}, data.steps.map(function (step) {
        return h("li", { class: cardClass }, h("strong", {}, step.title), h("p", {}, step.text));
      })),
      h("p", {}, "Cubre: ", data.covers.join("; ")),
      h("p", {}, "Fuera de alcance: ", data.outOfScope.join("; ")),
      refs(data.tests)
    ];
  }

  function supply() {
    return [
      h("h2", {}, "Cadena de suministro"),
      h("p", {}, "No hay SBOM. Una vulnerabilidad no listada aquí no significa cero hallazgos."),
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
    return [
      h("h2", {}, "Evidencias"),
      h("p", {}, "La vigencia frente al árbol actual es NO_CALCULABLE porque no hay commit. El hash de un informe no demuestra, por sí solo, que el resultado siga vigente."),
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

  function ficha(id) {
    const item = entities.get(id) || catalog.inconsistencies.find(function (entry) { return entry.id === id; });
    if (!item) return [h("p", {}, "No hay ficha para ", id)];
    const rows = Object.keys(item).filter(function (key) { return key !== "place"; }).map(function (key) {
      const value = item[key];
      const text = Array.isArray(value) ? value.join(", ") : (value && typeof value === "object" ? JSON.stringify(value) : String(value));
      return [key, hora(text)];
    });
    return [h("h2", {}, id), h("p", { class: "technical" }, "Ficha literal del catálogo o del cálculo."), table(["Campo", "Valor"], rows)];
  }

  function presentation() {
    document.body.classList.add("presenting");
    const slides = catalog.presentation;
    let index = 0;
    const box = h("section", { class: cardClass });
    function draw() {
      const slide = slides[index];
      box.replaceChildren(
        h("p", { class: "m-0 text-xs uppercase tracking-wide text-muted" }, "Diapositiva " + (index + 1) + " de " + slides.length + " · " + slide.minutes),
        h("h2", {}, slide.title),
        h("p", {}, slide.notes),
        slide.panels.indexOf("verdict") >= 0 ? h("p", {}, pill(snapshot.verdict.value)) : "",
        slide.panels.indexOf("risks") >= 0 ? list(catalog.risks.map(function (item) { return item.name + ": " + item.detail; })) : "",
        slide.panels.indexOf("usecases") >= 0 ? h("p", {}, catalog.useCases.map(function (item) { return item.id + " " + item.estado; }).join(" · ")) : "",
        h("div", { class: "mt-4 flex flex-wrap gap-2" },
          h("button", { type: "button", class: buttonClass, onclick: function () { index = Math.max(0, index - 1); draw(); } }, "Anterior"),
          h("button", { type: "button", class: buttonClass, onclick: function () { index = Math.min(slides.length - 1, index + 1); draw(); } }, "Siguiente"),
          h("button", { type: "button", class: buttonClass, id: "modo", onclick: function () { document.body.classList.toggle("executive"); } }, "Ejecutivo / técnico"),
          h("button", { type: "button", class: buttonClass, id: "cerrar", onclick: close }, "Cerrar")
        )
      );
      paintIcons(box);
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
      render();
    }
    document.addEventListener("keydown", onKey);
    draw();
    return [box];
  }

  const views = {
    "": dashboard,
    arquitectura: architecture,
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
    ficha: function () { return ficha(decodeURIComponent(location.hash.split("/")[2] || "")); }
  };

  function paintIcons(scope) {
    if (window.lucide && window.lucide.createIcons) window.lucide.createIcons({ root: scope });
  }

  function render() {
    liveCharts.splice(0).forEach(function (chart) { chart.dispose(); });
    const name = (location.hash.replace("#/", "").split(/[/?]/)[0]) || "";
    const view = views[name] || dashboard;
    const groups = [
      ["Lectura", ["", "arquitectura", "flujos", "casos"]],
      ["Controles", ["pilares", "madurez", "pruebas", "asvs", "amenazas", "rendimiento", "gates"]],
      ["Superficie", ["apis", "auditoria", "criptografia", "suministro"]],
      ["Gobierno", ["decisiones", "trazabilidad", "evidencias", "historial", "fuentes", "agentes"]]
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
