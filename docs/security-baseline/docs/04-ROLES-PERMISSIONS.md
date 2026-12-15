# Roles y permisos — matriz aprobada

D100–D109. Los ocho roles y 39 operaciones fueron aprobados por el usuario con los cambios explícitos de exportación para Administrador sistema y creación/exportación para Tramitador. Los códigos técnicos son candidatos de mapeo, no obligan a renombrar los existentes. `1` es capacidad funcional; `0` significa ausencia de capacidad en ese rol, no una regla DENY. Ningún `1` concede por sí solo acceso a un expediente. 

Abreviaturas: AS = Administrador sistema; ASE = Administrador seguridad; AT = Administrador tribunal; J = Juez; I = Ingresador; T = Tramitador; C = Consultor; AU = Auditor.

## Causas

| Permiso | Código propuesto | AS | ASE | AT | J | I | T | C | AU |
|---|---|---|---|---|---|---|---|---|---|
| Crear causa | CAUSA_CREAR | 0 | 0 | 0 | 0 | 1 | 1 | 0 | 0 |
| Listar causas | CAUSA_LISTAR | 0 | 0 | 0 | 1 | 0 | 1 | 1 | 0 |
| Buscar causas | CAUSA_BUSCAR | 0 | 0 | 0 | 1 | 0 | 1 | 1 | 0 |
| Visualizar causa | CAUSA_VISUALIZAR | 0 | 0 | 0 | 1 | 0 | 1 | 1 | 0 |
| Modificar causa | CAUSA_MODIFICAR | 0 | 0 | 0 | 1 | 0 | 1 | 0 | 0 |
| Exportar causa | CAUSA_EXPORTAR | 1 | 0 | 0 | 0 | 0 | 1 | 0 | 0 |

## Personas

| Permiso | Código propuesto | AS | ASE | AT | J | I | T | C | AU |
|---|---|---|---|---|---|---|---|---|---|
| Asociar persona | CAUSA_PERSONA_ASOCIAR | 0 | 0 | 0 | 1 | 1 | 1 | 0 | 0 |
| Buscar por RUT | PERSONA_BUSCAR_RUT | 0 | 0 | 0 | 1 | 0 | 1 | 1 | 0 |
| Buscar por nombre procesal | PERSONA_BUSCAR_NOMBRE_PROCESAL | 0 | 0 | 0 | 1 | 0 | 1 | 1 | 0 |
| Buscar por identidad histórica | PERSONA_BUSCAR_IDENTIDAD_HISTORICA | 0 | 0 | 0 | 1 | 0 | 0 | 0 | 0 |
| Visualizar persona | PERSONA_VISUALIZAR | 0 | 0 | 0 | 1 | 0 | 1 | 1 | 0 |
| Rectificar antecedentes | CAUSA_PERSONA_RECTIFICAR | 0 | 0 | 0 | 1 | 0 | 1 | 0 | 0 |
| Consultar historial | CAUSA_PERSONA_HISTORIAL_CONSULTAR | 0 | 0 | 0 | 1 | 0 | 1 | 0 | 0 |

## Documentos

| Permiso | Código propuesto | AS | ASE | AT | J | I | T | C | AU |
|---|---|---|---|---|---|---|---|---|---|
| Incorporar documento | DOCUMENTO_CREAR | 0 | 0 | 0 | 1 | 1 | 1 | 0 | 0 |
| Listar documentos | DOCUMENTO_LISTAR | 0 | 0 | 0 | 1 | 0 | 1 | 1 | 0 |
| Visualizar documento | DOCUMENTO_VISUALIZAR | 0 | 0 | 0 | 1 | 0 | 1 | 1 | 0 |
| Descargar documento | DOCUMENTO_DESCARGAR | 0 | 0 | 0 | 1 | 0 | 1 | 0 | 0 |
| Modificar documento | DOCUMENTO_MODIFICAR | 0 | 0 | 0 | 1 | 0 | 1 | 0 | 0 |
| Exportar documentos | DOCUMENTO_EXPORTAR | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |

## Reserva

| Permiso | Código propuesto | AS | ASE | AT | J | I | T | C | AU |
|---|---|---|---|---|---|---|---|---|---|
| Otorgar autorización | CAUSA_AUTORIZAR_ACCESO | 0 | 1 | 1 | 0 | 0 | 0 | 0 | 0 |
| Revocar autorización | CAUSA_REVOCAR_ACCESO | 0 | 1 | 1 | 0 | 0 | 0 | 0 | 0 |
| Aplicar reserva | CAUSA_RESERVAR | 0 | 1 | 1 | 0 | 0 | 0 | 0 | 0 |
| Levantar reserva | CAUSA_LEVANTAR_RESERVA | 0 | 1 | 1 | 0 | 0 | 0 | 0 | 0 |
| Consultar reglas | CAUSA_REGLAS_CONSULTAR | 0 | 1 | 1 | 1 | 0 | 0 | 0 | 1 |
| Simular políticas | CAUSA_REGLAS_SIMULAR | 0 | 1 | 1 | 0 | 0 | 0 | 0 | 0 |

## Políticas

| Permiso | Código propuesto | AS | ASE | AT | J | I | T | C | AU |
|---|---|---|---|---|---|---|---|---|---|
| Crear política | POLITICA_CREAR | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |
| Modificar borrador | POLITICA_MODIFICAR | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |
| Aprobar política | POLITICA_APROBAR | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |
| Publicar política | POLITICA_PUBLICAR | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |
| Retirar política | POLITICA_RETIRAR | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |

## Administración

| Permiso | Código propuesto | AS | ASE | AT | J | I | T | C | AU |
|---|---|---|---|---|---|---|---|---|---|
| Administrar usuarios | USUARIO_ADMINISTRAR | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| Administrar roles | ROL_ADMINISTRAR | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |
| Asignar roles | ROL_ASIGNAR | 1 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |
| Asignar permisos | PERMISO_ASIGNAR | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |
| Administrar grupos | GRUPO_ADMINISTRAR | 0 | 1 | 1 | 0 | 0 | 0 | 0 | 0 |
| Administrar tribunales | TRIBUNAL_ADMINISTRAR | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |

## Auditoría

| Permiso | Código propuesto | AS | ASE | AT | J | I | T | C | AU |
|---|---|---|---|---|---|---|---|---|---|
| Consultar auditoría | AUDITORIA_CONSULTAR | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 |
| Exportar evidencias | AUDITORIA_EXPORTAR | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 |
| Verificar integridad | AUDITORIA_VERIFICAR | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 |

## Reglas de aplicación

- Asignaciones múltiples, dinámicas y vigentes con ámbito global, competencia o tribunal. El permiso y su ámbito deben provenir de una misma asignación válida; no mezclar roles incompatibles.
- Juez no crea causas ni exporta según esta matriz, salvo otro rol compatible y autorización expresa. Un juez con ALLOW global válido puede ver causas futuras; no por su nombre de rol.
- Administrador sistema tiene `CAUSA_EXPORTAR`, pero no listar, buscar ni ver. Exportar requiere ALLOW por recurso/campo y doble control si es masivo. No usar exportación como vía de lectura implícita. Tramitador sí tiene crear y exportar; nadie tiene exportación documental independiente en la matriz inicial.
- Ingresador registra causa y antecedentes/documentos iniciales en transacción autorizada por ámbito de destino. No adquiere derecho posterior de lectura. La respuesta confirma operación sin revelar antecedentes no autorizados.
- Administrador seguridad puede crear/aprobar/publicar políticas, pero una misma identidad no aprueba su propia solicitud; autoridad independiente y revisión de versión exacta.
- Administrador tribunal gestiona reglas y grupos dentro del ámbito. No se concede lectura judicial por administración. Auditor accede solo a evidencia autorizada, no al expediente.
- Códigos no aprobados como `CAUSA_EXISTENCIA_CONSULTAR`, `PERSONA_VERSIONAR`, `PERSONA_CREAR`, permisos de observatorio o de aprobación genérica: inventariar y mapear a capacidades aprobadas cuando semánticamente equivalentes; cualquier nueva capacidad o asignación requiere decisión explícita. No crear privilegios silenciosamente. La aprobación operativa requiere competencia equivalente ya autorizada; si no existe, bloquear y escalar definición.
- Catálogo de acciones reconocido por backend; nuevos roles son configurables, nuevas operaciones necesitan implementación y pruebas. Separar identidades técnicas de roles humanos.
