# Guía de demostración integral

D198. Recorrido de diez etapas. Preparar laboratorio reproducible con fixtures sintéticos, credenciales entregadas por canal seguro, versiones y evidencias vigentes. No usar datos judiciales reales. Verificar componentes independientes y modo conjunto. Si un caso falla, mostrar estado real y alternativa de explicación basada en evidencia anterior válida (no fingir demo en vivo).

| Etapa | Acción | Resultado a mostrar |
|---|---|---|
| 1 | Ingresador crea causa y participantes/documento inicial. | Confirmación opaca, datos cifrados, sin lectura implícita. |
| 2 | Consultor sin ALLOW busca o abre directamente. | Sin resultados/indistinguible de inexistente; sin decrypt. |
| 3 | Admin tribunal otorga ALLOW a funcionario en ámbito propio. | Regla explícita, autoridad, auditoría; fuera de ámbito falla. |
| 4 | Funcionario autorizado consulta; juez global consulta causa nueva. | Solo causas/campos permitidos, autorización transversal. |
| 5 | Aplicar reserva parcial sobre documento y domicilio. | DENY prevalece; respuesta HTTP sin contenido restringido. |
| 6 | Inspección Oracle y flujo crypto. | Ciphertext, índice ciego, AAD y evidencia de decrypt autorizado. |
| 7 | Cambio de nombre y rectificación expresa. | Causa antigua mantiene nombre; nueva identidad/versión e historial protegido. |
| 8 | Revocar autorización en sesión activa. | Nuevas solicitudes bloqueadas; descarga restante se detiene según control. |
| 9 | Evidencia de pérdida/restauración Oracle + OpenBao. | Restore aislado, historia recuperable, revocaciones reconciliadas, RPO/RTO reales. |
| 10 | Observatorio. | Decisiones, trazas, pruebas, gates, madurez y riesgos con enlace a evidencia. |

Preparar casos E2E-01–24 y evidencia de cada etapa. Mostrar además Maker-Checker para exportación masiva/autoescalada, fallo OpenBao/PDP y auditoría. No ejecutar acciones destructivas en la presentación. No mostrar claves, tokens, shares, nombres/RUT reales ni documentos descifrados sensibles. Cierre: construir, proteger, verificar, recuperar, demostrar; distinguir qué está diseñado, implementado y verificado.
