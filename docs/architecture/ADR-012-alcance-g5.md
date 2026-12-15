# ADR-012 — Alcance de la evaluación de seguridad y de G5

**Fecha:** 2026-12-11  
**Estado:** decidido para la PoC por la reorientación de alcance solicitada. La aceptación institucional y de una publicación corresponde al equipo.

## Contexto

Las bases piden demostrar el control efectivo de una aplicación judicial. G5 rechazaba todo aviso alto o crítico detectado por OSV, incluidas bibliotecas que Maven solo resolvía para documentación. La presencia en un inventario demuestra que hay una versión afectada. Para decidir el efecto en la PoC también se necesita determinar dónde se empaqueta, carga o ejecuta esa versión y qué activos puede afectar.

## Dominios de evaluación

| Dominio | Qué se evalúa | Evidencia de la PoC |
|---|---|---|
| Seguridad funcional de la aplicación | Identidad, autorización granular por solicitud, causas y documentos reservados, denegaciones y auditoría | UC-01 a UC-07, matriz SEC y entradas ASVS exactas |
| Seguridad arquitectónica | Defensa en profundidad, Zero Trust, fronteras y aislamiento, privilegios, resiliencia y madurez | Arquitectura, STRIDE, G2, G6 y matriz de madurez |
| Seguridad de infraestructura | Oracle y cuentas de servicio, contenedores, redes, montajes y secretos, sistema operativo de la imagen | G1, guías operativas y Trivy en G5 |
| Dependencias de runtime | Librerías y recursos entregados con el JAR, código frontend, dependencias efectivas | SBOM del JAR y frontend, OSV y vínculo con la imagen |
| Cadena de construcción | Maven y plugins activos, dependencias de pruebas y de build, lockfiles, integridad, escaneo de fuente y artefacto, CI | G1 y G5, trazas Maven, SBOM, Semgrep, Gitleaks e historial |
| Herramientas auxiliares de desarrollo y documentación | Herramientas resueltas para trabajos opcionales, con posible influencia sobre el build o la entrega | Inventario y prueba de aislamiento en G5, con hallazgos visibles |

La vigencia de los controles se mantiene por artefacto, entorno y prueba. La madurez arquitectónica exige su propia evidencia. T11 recoge el suministro y la configuración del corte, mientras que V13 y V15 siguen referenciados como capítulos en la matriz ASVS.

## Decisión

G5 exige SBOM completos, SAST revisado, OSV con control positivo, Trivy de la imagen e inspección de secretos en fuente, JAR e historial. Los reportes deben vincularse al mismo JAR, a la misma imagen y a los insumos evaluados. El resultado publica cuatro grupos.

| Grupo | Criterio |
|---|---|
| Bloqueantes dentro del alcance | Hallazgos altos o críticos en el runtime, en el sistema operativo desplegado o en la construcción efectiva. Un fallo de cobertura, integridad, secretos o escaneo también impide aprobar. |
| Fuera del alcance, no bloqueantes | Hallazgos de herramientas auxiliares con aislamiento comprobado. Se preservan identificador, versión, severidad, procedencia y justificación. |
| Riesgos residuales | Hallazgos de menor severidad dentro del alcance y condiciones aún abiertas de operación o publicación. Se mantienen visibles y sujetos a seguimiento. |
| Pendientes de clasificación | Advertencias sin revisión o hallazgos sin severidad, atribución o prueba de aislamiento suficiente. G5 falla mientras haya pendientes. |

Para Maven Site 3.22.0, la excepción se limita a las coordenadas de Jetty 9.4.58.v20250814 cuya única procedencia es ese plugin. Se exige ausencia del JAR, del sistema de archivos de la imagen, del classpath de pruebas y de la distribución Maven. Las trazas de `clean verify`, de `resolve-plugins` y del empaquetado deben demostrar que el pipeline solo resuelve Site para el inventario, sin ejecutar sus objetivos ni cargar Site o Jetty en los classloaders observados. La receta revisada fija los comandos de construcción y el entrypoint de la aplicación. Sus cambios requieren volver a revisar la exposición antes de reclasificar. Ausencia de evidencia o uso efectivo vuelven a bloquear según severidad y clasificación. La excepción no se aplica a Guava ni a otras dependencias de la distribución Maven.

Se mantiene Maven Site en su estado actual. Se descartan el bloqueo por toda dependencia meramente resuelta y la exclusión global de herramientas de construcción. La primera opción desviaría el esfuerzo hacia documentación. La segunda dejaría sin evaluar dependencias capaces de comprometer el producto.

## Consecuencias

El resultado local reproducible puede verificar G5 y T11 para el corte de la PoC. La ejecución remota con el criterio nuevo se registra aparte y sigue siendo necesaria para aceptar una publicación mediante ese workflow. El mismo evaluador exige los criterios técnicos en CI y preserva la evidencia sanitizada en éxito o fallo. Las trazas Maven de depuración se mantienen en el runner, con publicación limitada a resumen, huellas y coordenadas. Un resultado local queda limitado al JAR y la imagen identificados.

Los avisos de Jetty siguen vigentes para trabajos que usen Maven Site fuera de este circuito. Si el plugin pasa a ejecutar objetivos en G5, aparece una segunda procedencia o cambia un insumo de aislamiento, se vuelve a evaluar la exposición. La prioridad de pruebas permanece en el acceso granular, contenido reservado, fronteras y secretos, trazabilidad, observabilidad, tolerancia a fallos y reproducibilidad.

[Matriz ASVS](../security/ASVS-MATRIX.md) · [Criterios de salida](../IMPLEMENTATION-PLAN.md) · [Decisión previa al cambio](../../evidence/g5/G5-REEJECUCION-2026-12-11.md)
