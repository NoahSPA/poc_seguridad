# Validación de consistencia del paquete documental

Comprobaciones locales del paquete, no pruebas del sistema UNIJUD:

- 19 documentos Markdown numerados 00–18.
- Registro D01–D202 completo, secuencial, sin IDs duplicados: 202 entradas.
- Estados del registro: ACTUALIZADA: 1, APROBADA: 152, PROPUESTA_PENDIENTE: 2, RATIFICADA_POR_BLOQUE: 47. Las ratificaciones son consolidación documental de decisiones previas; no nuevas aprobaciones.
- Matriz de 8 roles por 39 permisos y consistencia CSV/JSON comprobada.
- 133 escenarios de prueba sin IDs repetidos, de los cuales 24 son E2E. Todos tienen estado inicial NOT_EXECUTED en la plantilla; preservar resultados previos verificados.
- 10 gates de referencia; estados NOT_EVALUATED. JSON válidos.

No se inspeccionó ni ejecutó la aplicación, Oracle, OpenBao o el observatorio. No se ejecutó DDL, pruebas E2E, restauraciones ni escáneres. No se validó compatibilidad real de versiones. El registro y los documentos son una especificación, no una declaración de madurez medida.
