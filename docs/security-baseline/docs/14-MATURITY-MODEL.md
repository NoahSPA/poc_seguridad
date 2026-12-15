# Modelo de madurez basado en evidencias

D195,D197. Modelo interno inspirado en prácticas de verificación; no certificación OWASP SAMM ni ASVS. No asignar porcentajes discrecionales. Nivel por control acumulativo, con evidencias vigentes.

| Nivel | Criterio |
|---|---|
| 0 | No evaluado: evidencia insuficiente. |
| 1 | Definido: requisito y arquitectura documentados. |
| 2 | Implementado: código/configuración inspeccionados y trazados. |
| 3 | Verificado: pruebas reproducibles vigentes superadas. |
| 4 | Gestionado: verificación automatizada, monitoreo y regresiones controladas. |
| 5 | Demostrado y resiliente: verificación integral, fallos/recuperación cuando aplica. |

| Dominio | Peso |
|---|---:|
| Autorización y reserva | 25% |
| Criptografía y protección de datos | 20% |
| Identidad, roles y permisos | 10% |
| Administración y delegación | 10% |
| Modelo de datos e integridad | 10% |
| Auditoría y evidencias | 10% |
| Recuperación DR | 10% |
| Desarrollo y despliegue seguro | 5% |

Fórmula: porcentaje = suma(peso × nivel de dominio / 5); nivel ponderado = porcentaje/20. Propuesta operativa conservadora para agregar controles dentro de un dominio: usar mínimo de niveles de controles requeridos aplicables, con N/A justificado; validar este método con el equipo antes de publicar puntuación real. No confundir controles definidos con implementados; sin inventario no se publica porcentaje real (estado SIN EVALUAR). No usar los valores ficticios de simuladores de chat como mediciones. Si un control crítico falla, aceptación bloqueada independientemente del porcentaje.

Referencias oficiales: [ASVS 5.0.0](https://owasp.org/projects/ASVS), [SSDF SP 800-218 v1.1](https://csrc.nist.gov/Pubs/sp/800/218/Final), [OWASP SAMM](https://owaspsamm.org/), [NIST SP 800-57](https://csrc.nist.gov/pubs/sp/800/57/pt1/r5/final). ASVS nivel 2 referencia mínima propuesta y nivel 3 objetivo en controles sensibles aplicables. Registrar versión exacta de estándar, ID de requisito, aplicabilidad, evidencia, estado y justificación. No declarar nivel ASVS completo sin verificar todos los requisitos aplicables.
