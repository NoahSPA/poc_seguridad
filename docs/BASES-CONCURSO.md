# Bases — Concurso PoC de seguridad (UNIJUD — nuevo stack)

Plazo: viernes 18 de diciembre de 2026; presentación en vivo y entregables acordados.

## Propósito
Demostrar manejo total de la aplicación en Angular 22+ y Spring Boot 4: construir, ejecutar, asegurar, observar y explicar sin cajas negras no documentadas. Vertical slice de tramitación: consulta → reserva/sensibilidad → contenido protegido. Evidencia verificable y madurez para jefe de proyecto.
Manejo total: código/dependencias bajo control; build y arranque reproducible; configuración y secretos entendidos; políticas propias de auth, authz, cifrado, auditoría; consultar trazas y BD de PoC; operar y evolucionar sin dependencias opacas críticas.
Principios: confianza cero en cliente, mínimo privilegio, permisos efectivos por request, auditoría con IP/equipo, balance seguridad/rendimiento, herramientas justificadas y administrables sin nueva superficie innecesaria, diligencia documentada. Puede partir de PoC previa.

## Entregables
- Código: front y back ejecutables, guía reproducible para otro integrante, sin modificar legacy productivo.
- Documentación: matriz control → implementación → prueba, inventario APIs, catálogo auditoría, informe madurez (seguridad vs rendimiento, herramientas), guion presentación, registro IA.
- Cierre: demo en vivo 15–25 min, flujos UC + al menos una denegación/ataque de referencia en PoC aislada; idealmente opera otro integrante.

## Stack y herramientas
Angular 22+ (guards UX), Spring Boot 4, cookie HttpOnly, H2 u Oracle aislado, secretos por variables de entorno, diseño hacia KMS/IdP. Herramientas permitidas si: (1) justifican problema y necesidad, (2) no debilitan postura ni exponen puertos innecesarios, (3) el equipo puede instalar/configurar/actualizar/operar. Registrar nombre, versión, configuración mínima, riesgo y evidencia de pilares A–I.

## UC obligatorios
| ID | Requisito |
|---|---|
| UC-01 | Consulta causa pública (RIT, metadatos acordados). |
| UC-02 | Reservada/sensible: sin permiso 403 o resumen no identificable; con permiso flujo acotado. |
| UC-03 | Contenido reservado cifrado en BD con envelope AES-GCM; descifrado servidor autorizado. |
| UC-04 | Simulación sin funcionario real: sintéticos/anonimizados por defecto; acceso excepcional soporte/mantención por grant de administrador acotado a causa/recurso, TTL, motivo/ticket, auditado, revocable, sin auto-otorgamiento. En PoC representar modo excepcional con fixture protegido. |
| UC-05 | Logout/revocación de sesión; grant expirado denegado aunque front no actualice. |
| UC-06 | B delega a A lectura reservada temporal (ej. 30 min); evaluación en cada API. |
| UC-07 | Pesquisa por usuario/fecha, IP, dispositivo, acción, resultado; solo auditor; consulta auditada. |

## Pilares A–I
| Pilar | Requisito |
|---|---|
| A Autenticación | TLS, HttpOnly, sin PII/hash en token. |
| B Autorización | RBAC + atributos, dinámicos, recurso server-side, IDOR probado. |
| C Integridad | Validación, nonce/firma dispositivo en sensibles, rate limit login/contenido. |
| D Cliente | CSP, no innerHTML con datos usuario, CSRF, headers seguros. |
| E Cifrado | Ciphertext reservado en BD, claves maestras fuera de código, demo mantenedor sin lectura. |
| F Logs ops | Request ID, sin secretos, separados de auditoría. |
| G Pesquisa | Eventos server-side append-only: usuario, sesión, acción, recurso, resultado, IP/UA, dispositivo si aplica, UTC, catálogo. |
| H APIs | Inventario, deny default, BOLA/BFLA, DTO mínimo, sin tribunal/rol confiable del cliente, tests 401/403. |
| I Rendimiento | Controles proporcionales al riesgo, auditoría/cifrado acotados o asíncronos donde aplique, medición/narrativa. Nunca sacrificar authz/cifrado. |

Permisos efectivos = rol base ∪ grants activos no revocados, sujetos a restricciones obligatorias por request.

## Evaluación
Sin puntaje fijo; deliberación de todo el equipo tras demos del 18/12. Ganadora: mejor línea base arquitectónica para iterar, seguridad, cobertura UC/pilares, madurez, manejo operativo, rendimiento e informe. No necesariamente la más extensa.

## Escenarios de referencia
XSS/sesión, replay firma, IDOR causa/tribunal, deep link visualizador, simulación sin grant, mass assignment, BFLA admin, grant revocado/expirado, auto-otorgamiento, lectura directa BD (solo ciphertext). Resistir o documentar residual; evidencia reproducible en entorno autorizado.

## Fuera de alcance
MAO/APISIX completo, certificación formal, usuarios productivos masivos, migración histórica cifrada.

Nota de traspaso: síntesis fiel de las bases proporcionadas en el chat; se agregó la precisión de fixtures protegidos para evitar datos reales en la PoC.
