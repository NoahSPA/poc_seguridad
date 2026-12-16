# Modelo de amenazas

Complementa `docs/architecture/THREAT-MODEL.md` con el árbol vigente. STRIDE sobre el vertical nuevo.

| Amenaza | Vector | Control existente | Hueco |
| --- | --- | --- | --- |
| Spoofing | Cliente envía rol o tribunal | El modelo toma el usuario de la sesión | No reprobado en HTTP aquí |
| Tampering | Intercambio de sobre en la misma causa | GCM autentica el AAD `contenido:RIT` | SEC-2002 |
| Repudiation | Descarga o concesión | Bitácora del flujo histórico | SEC-2001 en el modelo |
| Information disclosure | Lectura sin permiso | Chequeo de permiso en servidor | Sin evidencia nueva de IDOR |
| Denial of service | App sin cuota junto a Oracle | Límites en el servicio Oracle | SEC-3003 |
| Elevation | Auto-otorgamiento | El modelo rechaza beneficiario igual al actor | Sin evento, la denegación no queda pesquisable |

Supuesto no garantizado: que el control del flujo histórico cubre todas las rutas que devuelven contenido. El código muestra lo contrario.
