# Riesgos residuales

Aunque se cierren los hallazgos abiertos, permanecen:

- Un operador con control del proceso y de las claves lee el contenido. El sobre no protege ese caso. Ya está en `SECURITY.md`.
- Un DBA privilegiado puede alterar filas de auditoría. El append-only de la cuenta de aplicación no ata al DBA.
- IP y User-Agent no identifican el equipo físico.
- El laboratorio de un solo host no demuestra continuidad institucional.
- La PoC usa datos sintéticos. Nada de esta pasada habla de causas reales.
- Dos formatos de sobre, si se conservan, exigen dos procedimientos de recuperación aunque cada uno sea correcto.

Estos residuales no rebajan la severidad de SEC-2001 a SEC-2005.
