# Riesgos del corte al modelo 1.0

Registrados en la inspección del 15-12-2026. No son una medición nueva de probabilidad. R01–R18 de `docs/18-RISK-REGISTER.md` siguen como riesgos de arquitectura del paquete, salvo donde una evidencia de la PoC ya los concreta.

| ID | Riesgo | Estado y mitigación |
|---|---|---|
| R-PoC-01 | Dos esquemas conviven y alguien lee negocio en ambos | La aplicación del modelo 1.0 usa un solo datasource destino. El legado queda archivado. |
| R-PoC-02 | Un gate histórico se publica como G01–G10 | El observatorio mantiene series distintas. G5 de suministro no es G05 de vulnerabilidades. |
| R-PoC-03 | La realineación deja en rojo SEC-036, SEC-037 y la simulación con `soporte-demo` | Aceptado. Esas pruebas dejan de ser criterio. La evidencia vieja se archiva y no se borra. |
| R-PoC-04 | UC-01 de las bases habla de causa pública y D61 exige causa restringida con antecedentes cifrados | La consulta de demostración usa la proyección autorizada. Carátula y antecedentes van cifrados. `causa_publica` no sigue como diseño. |
| R-PoC-05 | DR parcial y corpus Transit vacío en la aplicación principal | Sigue **BLOQUEADO**. CR-DR01 está PARTIAL. No se reclasifica. |
| R-PoC-06 | Un DBA ve cardinalidad y metadatos | Residual aceptado por el diseño. No se promete ocultarlo. |
| R-PoC-07 | Vaciar `UNIJUD_APP` sin respaldo, o crear el PDB nuevo y seguir apuntando al viejo | Respaldo verificable, un solo datasource destino y comprobación de que en el `UNIJUD_APP` destino no quedan tablas V1–V6. |
| R06, R07 | Pérdida de shares o respaldo Oracle incompatible con la KEK | Custodia física no aceptada. Restauración aislada pendiente. No se imprimen shares. |
| R14 | Avisos de cadena de suministro ya registrados en G5 histórico | Se conservan bajo el gate histórico. No se copian como PASS de G05. |
| R15 | El observatorio muestra un verde del modelo que no existe | G01–G10 nacen en **NOT_EVALUATED**. |
| R16 | Aparece un permiso fuera de la matriz, incluido el de D71 | No se siembra. D71 y D95 siguen propuestos. |
| R17 | La fecha 18-12-2026 empuja a recortar controles | El informe declara el corte real. Los gates críticos no se compensan con un promedio. |

La custodia Shamir 3 de 5 está constatada como configuración del laboratorio (`evidence/crypto/openbao/ceremonia-status.json`). La custodia física en una sola estación permanece sin aceptación y no convierte D174 en un cierre de R06.
