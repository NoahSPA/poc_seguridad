# Arquitectura y límites de confianza

## Componentes

```mermaid
flowchart LR
    U[Usuario] --> FE[Angular]
    FE --> API[Spring Boot / API / PEP]
    API --> PDP[PDP puro]
    PDP --> PIP[PIP atributos]
    PDP --> POL[Repositorio de políticas]
    ADM[PAP / delegación / aprobación] --> POL
    PIP --> DB[(Oracle)]
    POL --> DB
    PDP --> API
    API --> DATA[Servicios de dominio y proyección]
    DATA --> DB
    DATA --> CR[Servicio criptográfico]
    CR --> BAO[OpenBao Transit]
    API --> AUD[Auditoría]
    CR --> AUD
    ADM --> AUD
    AUD --> OBS[Observatorio protegido]
    BAO -. auditoría técnica .-> AUD
```

El PAP administra versiones, no se sitúa en el camino de decisión como fuente mutable no validada. El PDP no recupera texto plano ni entrega datos. El PIP obtiene identidad/estado, asignaciones, pertenencias, clasificación, jerarquía, políticas publicadas y revisión desde fuentes confiables. El PEP aplica decisiones en todos los puntos de entrada: HTTP, jobs, exportación, streaming, acceso directo a documentos, rutas internas y repositorios sensibles.

Separación de responsabilidades dentro del backend modular (no obliga a desplegar cuatro microservicios). Core de autorización puro, adaptadores Spring/Oracle/OpenBao. Backend genera proyección autorizada, no confiar en frontend. Ningún endpoint genérico de decrypt ni credenciales Transit en Angular. OpenBao no entiende políticas judiciales: sus ACL limitan identidades técnicas y el backend realiza la autorización funcional. No confiar en atributos suministrados por cliente.

## Fronteras y flujos

- Cliente ↔ backend: TLS, autenticación, datos mínimos; errores normalizados y controles contra enumeración. Roles/tribunal del cliente no son autoridad.
- Backend ↔ Oracle: cuenta DML de mínimo privilegio, datos cifrados y metadatos mínimos; separar migración, administración y auditoría.
- Backend ↔ OpenBao: TLS verificado, identidades técnicas acotadas; sin root ordinario. AAD y contexto derivados de recurso real.
- Backend/Oracle/OpenBao ↔ auditoría: correlación por identificadores opacos; registros técnicos sin contenido sensible. Separar integridad y custodia.
- Observatorio: inicia independientemente, lee evidencias persistidas y autorizadas; no es un canal paralelo para descifrado ni consulta de datos judiciales.
- DR: entorno aislado, identidad y credenciales controladas, reconciliación de revocaciones antes de publicar.

## Módulos candidatos

`identity`, `rbac`, `authorization/{domain,application,port,pdp,pep,pip,infrastructure}`, `policy/{administration,evaluation,condition,versioning}`, `delegation`, `approval`, `cryptography`, `securesearch`, `audit`. Integrar con organización real; no renombrar por estética. Interfaces candidatas: AuthorizationEngine, AuthorizationContext, AuthorizationDecision, PermissionResolver, SubjectResolver, ResourceHierarchyResolver, PolicyResolver, ConditionEvaluator, DelegationEvaluator, SecurityRevisionProvider, SecureDataProjection, CryptographicService, SecurityAuditService.

## Modos de ejecución

Backend, frontend y observatorio deben arrancar individualmente y documentarse con requisitos, dependencias, configuración no secreta, salud, stop y pruebas. Preservar inicio conjunto existente con modalidad Docker o consolas separadas, sin asumir comandos aún no inspeccionados. Entorno aislado y datos ficticios. No exponer servicios de datos al exterior.

## Límites

Un administrador Oracle privilegiado puede observar metadatos, cardinalidad y relaciones; un backend comprometido con permisos criptográficos es riesgo residual. No prometer protección contra control total simultáneo de aplicación, claves y custodia. Ver `11-THREAT-MODEL.md` y `18-RISK-REGISTER.md`.
