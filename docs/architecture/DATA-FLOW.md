# Flujos y fronteras de confianza

```mermaid
flowchart LR
    U[Navegador de PoC] -->|F1 HTTPS loopback| P[Spring Security y API]
    P -->|F2 contexto y sesión| S[Sesión del servidor]
    P -->|F3 consulta con DTO mínimo| J[Dominio judicial y BD aislada]
    P -->|Autorizar por solicitud| D[Política por rol y tribunal]
    D -->|Resolver estado vigente| J
    J -->|F4 clave por versión| K[Proveedor externo de KEK]
    J -->|F5 confirmar antes de entregar| A[Auditoría forense separada]
    P -->|Pesquisa para perfil auditor| A
    P -->|F6 identificador de solicitud| O[Operación]
```

F1 cruza del cliente no confiable al servidor. TLS y la lista de rutas están presentes en la línea base. El corte de identidad incorpora cookie HttpOnly, validación de sesión y protección de mutaciones. F2 separa credenciales y contexto del cliente. F3 aplica proyecciones públicas mínimas y controla acceso a la causa por rol y tribunal. F4 separa el acceso a la base del acceso a las claves. F5 usa credenciales distintas para agregar eventos y pesquisarlos. En local el almacén es un archivo H2; en Compose es el esquema `AUDIT_OWNER`. La entrega de documentos espera la confirmación de su evento. F6 correlaciona los mensajes operativos mediante un identificador de solicitud generado por el servidor.

## Invariantes

| Flujo | Invariante que no puede cruzar un módulo | Comportamiento ya cubierto por SEC |
| --- | --- | --- |
| Consulta pública | El adaptador lee el catálogo y no nombra `documento_reservado`. | SEC-002 |
| Causa reservada | El controlador pregunta al PDP y no al sobre. | SEC-003, SEC-004, SEC-005 |
| Entrega | Solo `ReservedDocumentVerification` junta autorización, sobre y bitácora. `Cipher` no sale de `cryptography`. | SEC-017, SEC-018, SEC-019, SEC-024 |
| Grant | `authorization` escribe el evento y no depende del cifrado. | SEC-008, SEC-009, SEC-010 |
| Sesión | `security` no llama al PDP ni al sobre. | SEC-001, SEC-013 |
| Pesquisa | El controlador de auditoría no depende del sobre ni del PDP de causas. | SEC-022, SEC-023 |
| Fallo de una dependencia | No hay ciclo entre los seis módulos. Un fallo de claves, política o bitácora no se compensa en otro módulo. | SEC-019, SEC-024, SEC-035 |

`ModuleBoundariesTest` comprueba la columna de módulos. Las pruebas SEC comprueban la columna de comportamiento. [Límites](ADR-011-limites-de-modulos.md)

Actores previstos: consulta, funcionarios de tribunales distintos, juez, administrador de permisos, soporte, auditor y mantenedor de BD. Los datos de demostración son sintéticos. Los roles y permisos se determinan del lado servidor. El operador del host tiene acceso privilegiado y queda fuera de la frontera que protege una cuenta de BD de la lectura de contenido reservado.
