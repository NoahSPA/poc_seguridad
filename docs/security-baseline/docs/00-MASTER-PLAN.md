# Plan maestro — PoC de seguridad UNIJUD

**Línea base conceptual 1.0 | 15-12-2026 | Seis bloques aprobados**

## Propósito y alcance

Demostrar que el equipo domina el nuevo stack y puede construir, asegurar, observar y recuperar una aplicación judicial sin cajas negras no documentadas. Vertical slice: creación de causa, consulta, política de reserva y sensibilidad, contenido protegido, rectificación histórica, revocación y recuperación. Datos sintéticos y volumen acotado; no es una plataforma productiva completa. Angular 22+, Spring Boot 4, Oracle 19c y OpenBao Transit son el stack de referencia. El observatorio es independiente.

## Decisiones centrales

1. Toda causa es restringida y sus antecedentes sensibles están cifrados; no existe acceso implícito. ALLOW explícito global, organizacional o particular puede cubrir causas futuras. La reserva no elimina el cifrado.
2. Identidad autenticada + permiso funcional vigente + ámbito válido + ALLOW aplicable + ausencia de DENY + evaluación confiable. DENY prevalece independientemente de origen. Fail Closed.
3. Sujetos: usuario, rol, tribunal, grupo y todos como destinatario controlado. Recursos: causa, sección, participante, documento, campo y versiones. Acciones independientes (crear/listar/buscar/ver/modificar/descargar/exportar/administrar). Reserva total y parcial, temporal, condicional y transversal.
4. Administración por delegación, separación de funciones, Maker-Checker para operaciones críticas, sin autoescalada ni acceso excepcional que salte DENY. Exportación independiente pero protegida.
5. Personas judiciales no son usuarios. Identidad civil versionada, participación procesal versionada, sin propagación de cambios. Causas y documentos versionados. Búsqueda exacta por RIT/RUC/RUT/nombre procesal e identidad histórica según permiso.
6. Cifrado directo autenticado y envelope documental; claves por propósito y ambiente, AAD, índices HMAC, rotación, DR coordinado, custodia 3/5 y reconciliación de revocaciones.
7. Evidencias, gates, auditoría append-only y madurez basada en pruebas. Ningún promedio compensa fallo crítico.

## Orden de lectura

| Bloque | Documento normativo de detalle | Decisiones finales |
|---|---|---|
| 1 | 04-ROLES-PERMISSIONS.md | D100–D109 |
| 2 | 05-SECURITY-ADMINISTRATION.md | D110–D120 |
| 3 | 06-AUTHORIZATION-ENGINE.md | D121–D138 |
| 4 | 07-DATA-MODEL.md | D139–D158 |
| 5 | 08-CRYPTOGRAPHY-OPENBAO.md y 09-DISASTER-RECOVERY.md | D159–D182 |
| 6 | 10–15, 17–18 | D183–D202 |

`03-DECISION-REGISTER.md` preserva las 202 entradas y ratificaciones. `01` requisitos; `02` arquitectura; `16` ejecución incremental; `17` demo; `18` riesgos. Los catálogos estructurados son referencia de comparación, no resultados.

## Criterio de precedencia y cambio

Decisión explícita posterior > decisión explícita anterior > propuesta técnica. No resolver una contradicción por conveniencia de implementación. Las propuestas del documento de datos (nombres y campos concretos) son modelo de referencia y no un DDL aplicado. La matriz de roles es exacta; el catálogo de códigos es de mapeo. Registrar nuevos ADRs sin renumerar D01–D202.

## Estado y entrega

Diseño conceptual: 6/6 bloques aprobados. Implementación y madurez: no evaluadas en este paquete. Preservar las pruebas previas con su evidencia y vigencia; no sustituir sus resultados por los estados iniciales de plantillas. La fecha indicada para presentación es viernes 18-12-2026; confirmar disponibilidad real y priorizar una demo honesta del vertical slice. No afirmar cumplimiento total ASVS ni readiness de producción.
