---
name: unijud-comentarios-metodo
description: >
  Documenta y revisa la cobertura Javadoc de métodos Java o TypeScript de la PoC
  con propósito, detalle y observación. Usar al crear o modificar métodos, o
  cuando pidan comentarios, propósito, detalle u observaciones.
---

# unijud-comentarios-metodo

## Cuándo actuar

Al crear o modificar un método en `backend/` o `frontend/src/`, agrega o actualiza su comentario en el mismo cambio.

Cuando el alcance diga “todos los métodos”, “documentación completa” o equivalente, realiza además una auditoría de cobertura sobre todos los `.java` del backend, incluidos métodos privados, constructores, overrides, métodos `@Bean`, callbacks y métodos estáticos de utilidad. No detengas la revisión en los archivos modificados.

Omite getters, setters y componentes de `record` que solo devuelven un campo. Comenta constructores y métodos privados si deciden, validan o producen un efecto.

## Formato

Un bloque inmediatamente encima del método, en español. Tres frases, en este orden y con estas etiquetas:

```java
/**
 * Propósito: por qué existe el método.
 * Detalle: qué hace, en orden: entrada, decisión, efecto y resultado.
 * Observación: límite, fallo cerrado, dato que no persiste o efecto lateral.
 */
```

En TypeScript usa el mismo bloque `/** */`.

- Propósito: una frase. El motivo, no el nombre del método repetido.
- Detalle: qué hace de verdad. Entrada, rama, efecto y valor de vuelta. No narres línea por línea.
- Observación: una restricción que el código no grita. Si no hay límite especial, indica el efecto que sí importa: sin estado, sin auditoría, cierra en vacío o no distingue dos fallos.

## Criterio de cobertura

Un método está documentado solo si tiene inmediatamente encima un bloque Javadoc con las tres etiquetas requeridas. La anotación `@Override` puede quedar entre el Javadoc y la firma; no reemplaza el Javadoc.

Incluye constructores y métodos de configuración si reciben dependencias, validan propiedades, crean beans o tienen efectos laterales. Incluye métodos privados cuando transforman datos, deciden, validan, persisten, cifran, descifran, registran auditoría o traducen errores.

Excluye únicamente:

- accesores implícitos de `record` que solo devuelven un campo;
- lambdas, bloques de inicialización y métodos generados por el compilador;
- `equals`, `hashCode` o `toString` triviales de un `record`, salvo que tengan lógica de seguridad o serialización propia.

Para verificar la cobertura, enumera los métodos candidatos con una herramienta estática o búsqueda reproducible, revisa manualmente los falsos positivos y registra los métodos excluidos y el motivo. No declares cobertura total solo porque el proyecto compila.

## Calidad del comentario

El comentario debe describir el comportamiento real del método, no repetir su nombre ni prometer controles que el código no ejecuta. Menciona transacciones, auditoría, cifrado, límites, respuestas vacías, excepciones o limpieza de memoria cuando sean parte del contrato. No incluyas secretos, credenciales, tokens, RIT reales, SQL completo ni datos sintéticos utilizables.

No uses `@param` ni `@return` además de estas tres frases. No pegues secretos, tokens, RIT reales ni SQL completo. No cites controles como verificados.

## Ejemplo

```java
/**
 * Propósito: responder la consulta de una causa pública sin exponer causas reservadas.
 * Detalle: normaliza el RIT; si es inválido devuelve error de formato y no consulta. Si es válido, busca solo la causa visible y devuelve vacío cuando no hay fila.
 * Observación: ausencia de fila y falta de permiso se responden igual; el repositorio ya filtra la visibilidad.
 */
public Answer execute(String input) {
```
