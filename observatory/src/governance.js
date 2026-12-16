(function () {
  window.renderGobiernoDatos = function (snapshot, ui) {
    const data = snapshot.governance;
    const h = ui.h;
    const card = ui.cardClass;
    if (!data || !data.meta) {
      return h("p", {}, "No hay instantánea de gobierno. Ejecuta scripts/data-governance.ps1 publish.");
    }
    const query = new URLSearchParams(location.hash.split("?")[1] || "");
    const modulo = query.get("modulo") || "resumen";
    const q = (query.get("q") || "").toLowerCase();
    const domain = query.get("dominio") || "";
    const tableName = query.get("tabla") || "";

    function go(params) {
      const next = new URLSearchParams(params);
      location.hash = "#/gobierno?" + next.toString();
    }

    function tabs() {
      const items = [
        ["resumen", "Resumen"],
        ["glosario", "Glosario"],
        ["diccionario", "Diccionario"],
        ["modelo", "Modelo"],
        ["sinteticos", "Sintéticos"],
        ["historial", "Historial"],
        ["calidad", "Calidad"]
      ];
      return h("div", { class: "mb-4 flex flex-wrap gap-2" }, items.map(function (item) {
        return h("button", {
          type: "button",
          class: ui.buttonClass + (modulo === item[0] ? " border-pine" : ""),
          onclick: function () { go({ modulo: item[0] }); }
        }, item[1]);
      }));
    }

    function banner() {
      return h("p", { class: "mb-4 text-sm text-muted" },
        "Instantánea ", ui.hora(data.meta.generatedAt),
        ". Huella ", data.meta.fingerprint.slice(0, 12),
        ". ", data.meta.note,
        data.meta.revision ? " Revisión " + data.meta.revision + "." : " Revisión Git no disponible.",
        " Oracle no fue consultado al publicar esta vista."
      );
    }

    function metric(label, value) {
      return h("article", { class: card }, h("p", { class: "m-0 text-xs uppercase tracking-wide text-muted" }, label), h("p", { class: "mb-0 mt-2 text-2xl font-semibold" }, String(value)));
    }

    function resumen() {
      const i = data.indicators;
      return h("div", {},
        h("div", { class: "grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3" },
          metric("Tablas", i.tables),
          metric("Columnas", i.columns),
          metric("Dominios", i.domains),
          metric("Relaciones físicas", i.physicalRelations),
          metric("Relaciones lógicas", i.logicalRelations),
          metric("Restricciones", i.integrityConstraints),
          metric("Registros sintéticos", i.syntheticRows),
          metric("Cobertura documentación", i.documentationCoverage + "%"),
          metric("Cobertura columnas", i.columnDocumentationCoverage + "%"),
          metric("Cobertura sintética", i.syntheticCoverage + "%"),
          metric("Cobertura de pruebas", i.testCoverage + "%"),
          metric("Sincronización", i.sync),
          metric("Modelo desplegado", data.deployedState),
          metric("Madurez", i.maturity.level + " " + i.maturity.name)
        ),
        h("p", { class: "mt-4 text-sm text-muted" },
          "Última modificación del archivo de esquema: ", ui.hora(i.schemaRevision),
          ". Última verificación: ", i.lastVerification ? ui.hora(i.lastVerification) : "no verificada en esta instantánea",
          "."
        )
      );
    }

    function filters(extra) {
      return h("form", {
        class: "mb-4 flex flex-wrap gap-2",
        onsubmit: function (event) {
          event.preventDefault();
          const body = new FormData(event.target);
          go(Object.assign({ modulo: modulo }, extra || {}, {
            q: body.get("q") || "",
            dominio: body.get("dominio") || "",
            tabla: body.get("tabla") || ""
          }));
        }
      },
        h("input", { name: "q", value: q, placeholder: "Buscar", class: "rounded-lg border border-line bg-card px-3 py-2 text-sm" }),
        h("select", { name: "dominio", class: "rounded-lg border border-line bg-card px-3 py-2 text-sm" },
          h("option", { value: "" }, "Todos los dominios"),
          data.domains.map(function (item) {
            return h("option", { value: item.id, selected: domain === item.id }, item.title);
          })
        ),
        h("button", { class: ui.buttonClass, type: "submit" }, "Filtrar")
      );
    }

    function tables() {
      return data.tables.filter(function (table) {
        if (domain && table.domainId !== domain) return false;
        if (!q) return true;
        return (table.name + " " + table.functionalName + " " + (table.purpose || "")).toLowerCase().includes(q);
      });
    }

    function glosario() {
      const selected = data.tables.find(function (table) { return table.name === tableName; });
      if (selected) {
        return h("article", { class: card },
          h("h3", { class: "mt-0" }, selected.functionalName),
          h("p", {}, selected.name, " · ", selected.domain),
          h("p", {}, "Propósito (", selected.purposeProvenance, "): ", selected.purpose || "sin documentación"),
          h("p", {}, "Responsabilidad: ", selected.responsibility),
          h("p", {}, "Justificación: ", selected.justification || "pendiente"),
          h("p", {}, "Ciclo de vida: ", selected.lifecycle),
          h("p", {}, "Sensibilidad: ", selected.sensitivity),
          h("p", {}, "Registros sintéticos: ", String(selected.syntheticCount)),
          h("p", {}, "Decisiones: ", (selected.decisions || []).join(", ") || "sin referencia en anotaciones"),
          h("p", {}, "Pruebas: ", (selected.tests || []).join(", ") || "sin vínculo declarado"),
          h("h4", {}, "Relaciones"),
          h("ul", {}, selected.relations.map(function (relation) {
            return h("li", {}, relation.kind, " ", relation.name, " → ", relation.to);
          })),
          h("button", { type: "button", class: ui.buttonClass, onclick: function () { go({ modulo: "diccionario", tabla: selected.name }); } }, "Diccionario"),
          h("button", { type: "button", class: ui.buttonClass, onclick: function () { go({ modulo: "sinteticos", tabla: selected.name }); } }, "Sintéticos"),
          h("button", { type: "button", class: ui.buttonClass, onclick: function () { go({ modulo: "modelo", tabla: selected.name, vista: "tabla" }); } }, "Modelo")
        );
      }
      return h("div", {}, filters(), h("div", { class: "grid gap-3" }, tables().map(function (table) {
        return h("button", {
          type: "button",
          class: card + " text-left",
          onclick: function () { go({ modulo: "glosario", tabla: table.name }); }
        }, h("strong", {}, table.name), h("p", { class: "mb-0 text-sm text-muted" }, table.purpose || "Sin propósito documentado"));
      })));
    }

    function diccionario() {
      const rows = data.dictionary.filter(function (column) {
        if (tableName && column.table !== tableName) return false;
        if (q && !(column.table + "." + column.column + " " + (column.description || "")).toLowerCase().includes(q)) return false;
        return true;
      }).slice(0, 200);
      return h("div", {}, filters(),
        h("p", { class: "text-sm text-muted" }, "El tipo, la nulabilidad y las claves salen del DDL. La descripción funcional solo aparece si está declarada."),
        h("div", { class: "overflow-x-auto" }, h("table", { class: "w-full text-left text-sm" },
          h("thead", {}, h("tr", {}, ["Tabla", "Columna", "Tipo", "Nulo", "Descripción", "Origen"].map(function (title) {
            return h("th", { class: "py-2 pr-3" }, title);
          }))),
          h("tbody", {}, rows.map(function (column) {
            const type = column.type + (column.length ? "(" + column.length + ")" : "");
            return h("tr", {},
              h("td", { class: "py-1 pr-3" }, column.table),
              h("td", { class: "py-1 pr-3" }, column.column),
              h("td", { class: "py-1 pr-3" }, type),
              h("td", { class: "py-1 pr-3" }, column.nullable ? "sí" : "no"),
              h("td", { class: "py-1 pr-3" }, column.description || "pendiente de revisión"),
              h("td", { class: "py-1 pr-3" }, column.descriptionProvenance)
            );
          }))
        ))
      );
    }

    function modelo() {
      const vista = query.get("vista") || "global";
      const focus = tableName;
      const zoom = Math.min(2, Math.max(0.6, Number(query.get("z") || "1") || 1));
      const visible = data.tables.filter(function (table) {
        if (vista === "dominio" && domain && table.domainId !== domain) return false;
        if (vista === "tabla" && focus) {
          const related = new Set([focus]);
          data.relations.forEach(function (relation) {
            if (relation.from === focus) related.add(relation.to);
            if (relation.to === focus) related.add(relation.from);
          });
          if (!related.has(table.name)) return false;
        }
        if (vista === "seguridad" && table.sensitivity === "INTERNO" && table.domainId !== "criptografia") return false;
        if (q && !table.name.includes(q)) return false;
        return true;
      });
      const width = 1100;
      const height = Math.max(420, visible.length * 36);
      const positions = new Map();
      visible.forEach(function (table, index) {
        positions.set(table.name, { x: 40 + (index % 2) * 520, y: 30 + Math.floor(index / 2) * 72 });
      });
      const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
      svg.setAttribute("viewBox", "0 0 " + width + " " + height);
      svg.setAttribute("class", "bg-paper");
      svg.style.width = Math.round(width * zoom) + "px";
      svg.style.height = Math.round(height * zoom) + "px";
      data.relations.forEach(function (relation) {
        const from = positions.get(relation.from);
        const to = positions.get(relation.to);
        if (!from || !to) return;
        const line = document.createElementNS("http://www.w3.org/2000/svg", "line");
        line.setAttribute("x1", String(from.x + 180));
        line.setAttribute("y1", String(from.y + 16));
        line.setAttribute("x2", String(to.x));
        line.setAttribute("y2", String(to.y + 16));
        line.setAttribute("stroke", relation.kind === "fisica" ? "#0f766e" : "#b45309");
        svg.append(line);
      });
      visible.forEach(function (table) {
        const pos = positions.get(table.name);
        const group = document.createElementNS("http://www.w3.org/2000/svg", "g");
        const box = document.createElementNS("http://www.w3.org/2000/svg", "rect");
        box.setAttribute("x", String(pos.x));
        box.setAttribute("y", String(pos.y));
        box.setAttribute("width", "220");
        box.setAttribute("height", "36");
        box.setAttribute("rx", "8");
        box.setAttribute("fill", focus === table.name ? "#0f766e" : "#ffffff");
        box.setAttribute("stroke", "#0f766e");
        const label = document.createElementNS("http://www.w3.org/2000/svg", "text");
        label.setAttribute("x", String(pos.x + 8));
        label.setAttribute("y", String(pos.y + 22));
        label.setAttribute("font-size", "12");
        label.textContent = table.name;
        group.append(box, label);
        group.addEventListener("click", function () { go({ modulo: "glosario", tabla: table.name }); });
        svg.append(group);
      });
      const host = h("div", { id: "er-host", class: "overflow-auto rounded-xl border border-line" });
      host.append(svg);
      const views = ["global", "dominio", "tabla", "dependencias", "seguridad"];
      return h("div", {},
        h("div", { class: "mb-3 flex flex-wrap gap-2" }, views.map(function (item) {
          return h("button", { type: "button", class: ui.buttonClass, onclick: function () { go({ modulo: "modelo", vista: item, dominio: domain, tabla: tableName, q: q }); } }, item);
        }),
          h("button", { type: "button", class: ui.buttonClass, onclick: function () { go({ modulo: "modelo", vista: vista, dominio: domain, tabla: tableName, q: q, z: String(Math.min(2, zoom + 0.2)) }); } }, "Acercar"),
          h("button", { type: "button", class: ui.buttonClass, onclick: function () { go({ modulo: "modelo", vista: vista, dominio: domain, tabla: tableName, q: q, z: String(Math.max(0.6, zoom - 0.2)) }); } }, "Alejar"),
          h("button", { type: "button", class: ui.buttonClass, onclick: function () { host.requestFullscreen && host.requestFullscreen(); } }, "Pantalla completa"),
          h("button", { type: "button", class: ui.buttonClass, onclick: function () { download("modelo.mmd", data.erMermaid); } }, "Exportar Mermaid"),
          h("button", { type: "button", class: ui.buttonClass, onclick: function () { download("modelo.json", JSON.stringify(data.relations)); } }, "Exportar relaciones")
        ),
        filters({ vista: vista, tabla: tableName }),
        host,
        h("p", { class: "text-sm text-muted" }, "Verde: relación física. Ámbar: relación lógica. Elegir una tabla abre su glosario.")
      );
    }

    function sinteticos() {
      const rows = tables();
      return h("div", {}, filters(),
        h("p", { class: "text-sm text-muted" }, "Conteos leídos de las semillas SQL versionadas. No hay conexión a Oracle. Solo se muestran ejemplos de columnas de catálogo."),
        rows.map(function (table) {
          return h("article", { class: card + " mb-3" },
            h("h3", { class: "mt-0" }, table.name),
            h("p", {}, "Registros en semilla: ", String(table.syntheticCount), ". ", table.emptyJustification || ""),
            (table.samples || []).length
              ? h("pre", { class: "overflow-auto text-xs" }, JSON.stringify(table.samples, null, 2))
              : h("p", {}, "Sin ejemplo seguro publicado.")
          );
        })
      );
    }

    function historial() {
      return h("div", {}, (data.history || []).map(function (entry) {
        return h("article", { class: card + " mb-3" },
          h("p", {}, ui.hora(entry.recordedAt), " · ", entry.fingerprint.slice(0, 12)),
          h("p", {}, entry.justification),
          h("p", {}, "Revisión: ", entry.revision || "no determinada", ". Autor: ", entry.author || "no determinado por el repositorio."),
          h("ul", {}, (entry.events || []).slice(0, 30).map(function (event) {
            return h("li", {}, event.kind, " ", event.table || "", " ", event.column || "");
          }))
        );
      }));
    }

    function calidad() {
      return h("div", { class: "grid gap-2" }, data.findings.slice(0, 80).map(function (finding) {
        return h("article", { class: card }, ui.pill(finding.estado), h("span", {}, " ", finding.detail));
      }));
    }

    const body = {
      resumen: resumen,
      glosario: glosario,
      diccionario: diccionario,
      modelo: modelo,
      sinteticos: sinteticos,
      historial: historial,
      calidad: calidad
    }[modulo] || resumen;

    return h("section", {},
      h("h2", { class: "mb-2 text-2xl font-semibold" }, "Gobierno de datos"),
      banner(),
      tabs(),
      body()
    );
  };

  function download(name, text) {
    const blob = new Blob([text], { type: "text/plain" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = name;
    link.click();
    URL.revokeObjectURL(url);
  }
}());
