# Ensayo de continuidad del vertical reservado

El custodio de respaldos conserva el inventario de alias y versiones del SCN elegido, los hashes del corpus sintético y las dos copias independientes del snapshot. El responsable Oracle identifica SCN, DBID, redo y backup RMAN. El responsable de seguridad verifica la firma de activación con una raíz externa y coteja fecha, entorno, generación de sellado e identidades de las copias. Los tres roles registran los identificadores opacos de evidencia y la hora UTC en el acta.

## Orden del ensayo

1. Antes del respaldo, generar documentos sintéticos de 1 KiB, 100 KiB, 1 MiB y 10 MiB. Incluir documentos con versiones KEK distintas y un subconjunto reenvuelto. Registrar por fila UUID, versión de contenido, versión de KEK presente al SCN y SHA-256 de los bytes originales. Mantener los CSV del corpus bajo control del operador.
2. El DBA verifica el conjunto RMAN y restaura en un destino nuevo aislado. Registrar primer y último SCN recuperados, fecha de corte y diferencia respecto del objetivo. El operador del KMS comprueba copias y material de sellado antes de restaurar en un volumen nuevo. El tráfico del servicio sigue cerrado durante la reconciliación.
3. Comprobar canarios de **todas** las versiones necesarias y que la política y los permisos restaurados son vigentes. Reconciliar revocaciones posteriores al snapshot y emitir identidades nuevas. Los custodios verifican el desbloqueo con umbral suficiente y registran el rechazo con umbral insuficiente.
4. Leer el corpus completo por la ruta de negocio autorizada. Calcular SHA-256 de los bytes recibidos y exportar idénticas columnas para el inventario recuperado. Ejecutar la comparación desde la raíz del proyecto.

```powershell
./scripts/verify-crypto-recovery.ps1 -ExpectedCsv $corpusPrevio -RecoveredCsv $corpusRecuperado
```

5. Conservar el resumen y la salida del proceso junto al acta del ensayo. La comparación comprueba identidad, integridad y versión de cada documento en ese punto. La evidencia de RMAN, de restauración Raft y de autorización se recoge en sus propias pruebas. La continuidad exige todas esas comprobaciones.
6. Ante una copia corrupta, registrar el fallo y ensayar la segunda copia. Si faltan versiones de clave, detener la habilitación de tráfico. Medir RTO hasta la primera operación segura después de reconciliar políticas. Registrar RPO con el punto Oracle realmente recuperado y cualquier diferencia entre inventarios.

## Compromiso y operación

Ante indicios de compromiso de KEK o credenciales, detener nuevas escrituras, aislar identidades y preservar registros. Identificar versiones, artefactos y copias afectados. Seguridad decide sobre recifrado con DEK nuevas y KEK independiente. Conservar material histórico mientras existan respaldos retenidos. La restauración administrativa requiere intervención humana y doble autorización para una restauración forzada en un destino limpio.

Para E25 registrar, por tamaño y concurrencia, duración individual de lectura y escritura, línea base, errores, CPU, arranque en frío, p50, p95 y p99. Medir generación de DEK, unwrap y rewrap por separado. Las alertas operativas deben distinguir indisponibilidad, fallo de autenticación GCM, escritura bloqueada por activación y antigüedad del respaldo. Usar etiquetas agregadas y un identificador opaco de solicitud.
