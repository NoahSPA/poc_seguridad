---
name: unijud-comentarios-metodo
description: >
  Documenta cada método con propósito, detalle de lo que hace y una observación.
  Usar al crear o modificar métodos en Java o TypeScript de la PoC, o cuando
  pidan comentarios, propósito, detalle u observaciones de un método.
---

# unijud-comentarios-metodo

## Cuándo actuar

Al crear o modificar un método en `backend/` o `frontend/src/`, agrega o actualiza su comentario en el mismo cambio. No recorras métodos que no tocaste.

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
