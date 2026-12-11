# Arquitectura del observatorio

Estado: **PROPUESTA**. ADR-OBS-001 no es una decisión institucional.

## Problema

La PoC ya tiene documentos, pruebas narradas y mediciones. Hace falta consultarlas sin arrancar la aplicación y sin convertir un diseño pendiente en un componente existente.

## Decisión

Sitio estático de HTML, CSS y JavaScript. Node genera, valida y sirve en loopback. El navegador no descarga nada: Tailwind CSS se compila a `dist/styles.css`, y Lucide y Apache ECharts se copian a `dist/vendor/`. No hay CDN. Los datos viven en JSON versionable. El cálculo de gates y madurez está en un módulo puro.

Tailwind mantiene la interfaz responsive. Lucide aporta el conjunto de iconos local. ECharts dibuja barras solo con cifras del catálogo: recuentos de pruebas, estados de gates, nivel actual frente al objetivo y p95 declarado o extraído frente a su umbral. La arquitectura sigue en SVG. No se grafican probabilidades STRIDE ni mediciones sin cifra o de procedencia inferida.

Se descartó embeber el portal en el JAR: aumentaría la superficie de la PoC. Se descartó cargar el gráfico desde un CDN: impediría el uso sin red.

## Frontera

```mermaid
flowchart LR
  docs[Documentos, evidencias y código] --> catalog[data JSON]
  catalog --> engine[evaluate.mjs]
  engine --> dist[dist estático]
  dist --> browser[Navegador local]
  poc[PoC en ejecución] -. sin conexión .-> dist
```

El navegador no llama a la API, no abre la base y no lee `.poc/`. Los reportes se tratan como datos. El generador no evalúa su contenido como código.

`scripts/lib/surefire.mjs` lee etiquetas y atributos de Surefire. Ignora texto, CDATA y propiedades. Conserva, como máximo, 160 caracteres del atributo `message` de un fallo, error u omisión, y lo descarta si activa el detector de secretos.

## Procedencia

| Procedencia | Puede aprobar un gate o un nivel |
| --- | --- |
| extraido, declarado | Sí, si la regla lo exige |
| inferido | No |
| pendiente_validacion, sin_evidencia | No |

Un caso de uso obligatorio no puede quedar `NO APLICABLE`. `UC-02` está `VERIFICADO` con procedencia `inferido`: las pruebas SEC-003 a SEC-005 están narradas, pero el plan no escribe ese estado del caso. Por eso no cierra G3.

## Madurez

Niveles 0 a 5, acumulativos, internos. No son certificación ni puntaje del concurso. El veredicto usa el mínimo de las dimensiones críticas y los ocho gates. `average` queda en `null` a propósito.

El nivel 5 exige aceptación humana registrada. No consta.

## Quality gates

Cada criterio tiene una regla con nombre. `FAIL` produce `FALLIDO`. `MISSING` produce `NO EVALUADO` si no hubo un `FAIL`. Solo ocho `APROBADO` producen veredicto `APTO`. En esta instantánea G7 puede estar aprobado para 1 y 10 sesiones y el veredicto seguir siendo `NO APTO`.

## Seguridad del portal

- Textos insertados con nodos de texto, no con HTML interpretado.
- JSON embebido con `<` neutralizado.
- Servidor estático limitado a `dist/`, en `127.0.0.1`, con CSP y `nosniff`.
- El escáner del catálogo rechaza patrones de clave privada, JWT y asignaciones de contraseña.
- Tema claro u oscuro en `localStorage`, sin otra persistencia.

## Reloj

Los instantes del portal usan un desplazamiento fijo de tres horas respecto de UTC, escrito `YYYY-MM-DDTHH:mm:ss-03:00`. No sigue el horario civil de verano o invierno. Un registro que ya estaba en UTC se convierte al mismo instante.

## Historial

`observatory:update` guarda un JSON de indicadores. No rellena el pasado. Menos de dos snapshots no forman una tendencia y la ausencia no se dibuja como cero.

## Qué no afirma

No afirma cumplimiento ASVS, cero vulnerabilidades, ni que el JAR citado por G7 sea el árbol actual. Esos límites se ven en el tablero.
