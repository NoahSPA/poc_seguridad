# Dictamen final

**APROBACIÓN CONDICIONADA** de la PoC para el concurso. Confianza media. No es autorización de producción.

1. Cumplimiento: UC-01 a UC-07 están **parcialmente cumplidos o no verificados** en el árbol vigente. Ninguno queda SUPERADO. Ver `data/cumplimiento.json`.
2. Fortalezas: el diseño histórico (sesión opaca, denegación, sobre, bitácora previa, fallo cerrado) está escrito y tiene evidencias de cortes anteriores.
3. Debilidades: dos motores, evidencia desanclada del árbol, recuperación no ensayada.
4. Altos abiertos: SEC-2001, SEC-2002, SEC-2003, SEC-2004 (bloqueado), SEC-2005, SEC-3001. Ningún crítico confirmado con explotación HTTP.
5. Residuales: DBA sobre la bitácora, control total del proceso, laboratorio de un solo host. Ver `12-RIESGOS-RESIDUALES.md`.
6. Madurez: dimensiones entre 1 y 3. Recuperación en 1. Sin promedio. Ver `data/madurez.json`.
7. Cobertura: alta en el código del modelo y en el probe JCA; baja en frontend, grants Oracle y reejecución dinámica.
8. Condiciones: las cuatro del resumen ejecutivo.
9. Concurso: demostrable si la narrativa separa el flujo histórico verificado en su corte y no atribuye esa verificación al modelo ni a Transit global.
10. Límites: sin navegador, sin Oracle en vivo, sin restore, sin suite SEC repetida.
11. Recomendación: cerrar P0 antes de afirmar que todo el árbol cumple las bases. No bajar severidades para alinear el observatorio.
12. Confianza media porque los altos de código se leyeron en fuente y el probe JCA existe, y porque el comportamiento HTTP del modelo no se volvió a ejercer.

## Respuestas

- ¿Cumple las bases? No de forma íntegra en el árbol vigente. El corte histórico se acerca y no fue revalidado.
- ¿Dónde las supera? No hay requisito SUPERADO. La bitácora con cuentas separadas y el fallo cerrado del flujo histórico son cumplimiento del diseño, no un extra demostrado hoy.
- ¿Qué no se puede demostrar? Recuperación del corpus, gates del árbol actual, frontend en vivo, IDOR HTTP del modelo.
- ¿Falsa sensación? Gates en verde con `bindsCurrentTree`, madurez que puede subir con una medición nula, y un vertical que cifra sin la auditoría que el otro flujo sí tiene.
- ¿Garantías rotas? Mediación completa y trazabilidad del modelo.
- ¿Información judicial consistente? No, mientras existan dos canales.
- ¿Cifrado recuperable? No acreditado de forma conjunta.
- ¿Accesos trazables? En el flujo histórico documentado, sí. En el modelo, no.
- ¿Seguridad ante fallos? Documentada en el flujo histórico. El modelo no muestra fallo cerrado de bitácora.
- ¿Dominio del equipo? El código es legible y las guías existen. Falta el ensayo de otra persona (G8).
- ¿Un auditor puede reproducir? El probe JCA y la lectura estática, sí. SEC-001 a SEC-035, solo en sus cortes originales.
- ¿Qué elevaría el estándar? P0 y P1 de `data/plan-remediacion.json`.
- ¿Qué impide una evolución productiva? Ausencia de un solo PEP, recuperación no ensayada, evidencia no ligada al artefacto y laboratorio compartido.
