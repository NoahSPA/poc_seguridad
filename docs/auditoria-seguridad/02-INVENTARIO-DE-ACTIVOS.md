# Inventario de activos

Inventario de auditoría, no un reemplazo de `docs/discovery/TECHNOLOGY-INVENTORY.md`.

| Activo | Rol | Dato sensible | Nota de esta pasada |
| --- | --- | --- | --- |
| Angular 22 | Presentación | Sesión en cookie, no en almacenamiento revisado aquí | UI modificada; sin recorrido de navegador |
| Spring Boot 4 / Java 25 | PEP, dominio, cifrado | Contenido reservado en claro solo en proceso | Dos caminos: flujo histórico y `features/modelo` |
| Oracle 19c de laboratorio | Persistencia | Ciphertext y metadatos | PDB `UNIJUDPDB` compartido con pruebas; no consultado en esta pasada |
| OpenBao Transit | Custodia de un corpus | Claves de ese corpus | No gobierna `ReservadoOperativo` |
| KEK de entorno `POC_KEK_Vn` | Custodia del modelo y del sobre legado | Material de clave | Fuera de Git; no se leyó el valor |
| Bitácora | Evidencia forense | Actor, recurso, resultado | El modelo no escribe en ella |
| Observatorio | Lectura de estado | Ningún secreto previsto | Declara otro corte como vigente |
| Docker Compose | Laboratorio | Secretos de archivo local | App sin cuotas; Oracle con límites |

Activos críticos: ciphertext judicial sintético, claves, bitácora y decisiones de acceso. La pérdida de clave sin copia ensayada es el escenario de pérdida irreversible que queda sin prueba.
