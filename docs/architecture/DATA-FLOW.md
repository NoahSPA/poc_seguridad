# Flujos y fronteras de confianza

```mermaid
flowchart LR
    U[Navegador de PoC] -->|F1 HTTPS loopback| P[Spring Security y API]
    P -->|F2 contexto y sesión| S[Sesión del servidor]
    P -->|F3 consulta con DTO mínimo| J[Dominio judicial y BD aislada]
    P -->|Autorizar por solicitud| D[Política por rol y tribunal]
    D -->|Resolver estado vigente| J
    J -->|F4 clave por versión| K[Proveedor externo de KEK]
    J -->|F5 confirmar antes de entregar| A[Auditoría forense en H2 de archivo]
    P -->|Pesquisa para perfil auditor| A
    P -->|F6 identificador de solicitud| O[Operación]
```

F1 cruza del cliente no confiable al servidor. TLS y la lista de rutas están presentes en la línea base. El corte de identidad incorpora cookie HttpOnly, validación de sesión y protección de mutaciones. F2 separa credenciales y contexto del cliente. F3 aplica proyecciones públicas mínimas y controla acceso a la causa por rol y tribunal. F4 separa el acceso a la base del acceso a las claves. F5 usa credenciales distintas para agregar eventos y pesquisarlos. La entrega de documentos espera la confirmación de su evento. F6 correlaciona los mensajes operativos mediante un identificador de solicitud generado por el servidor.

Actores previstos: consulta, funcionarios de tribunales distintos, juez, administrador de permisos, soporte, auditor y mantenedor de BD. Los datos de demostración son sintéticos. Los roles y permisos se determinan del lado servidor. El operador del host tiene acceso privilegiado y queda fuera de la frontera que protege una cuenta de BD de la lectura de contenido reservado.
