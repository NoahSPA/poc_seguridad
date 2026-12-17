# ADR-016 · Activación de escrituras coordinada en Oracle

**Estado:** Aprobado · 16 de diciembre de 2026. Implementado en la PoC. La activación operativa de escrituras sigue su protocolo propio.

Se conserva el formato de sobre histórico de ADR-013 y se sustituye la aprobación v1 por v2. El servicio y el proceso de mantenimiento verifican la misma aprobación firmada. Oracle conserva el digest de los bytes aprobados, la versión KEK, el vencimiento y la secuencia monotónica bajo una fila singleton inicialmente cerrada.

Un trigger Oracle toma esa fila al insertar o modificar wrappers. Java vuelve a comparar los bytes firmados y el pin en la transacción que mantiene el bloqueo. La cuenta de aplicación y la de mantenimiento pueden leer la fila, mientras el responsable de activación en Oracle controla su transición. El protocolo conserva un único orden para escrituras, revocación y rotación coordinada. El agente de persistencia obtiene la DEK y la observación del gestor antes de iniciar la transacción de escritura.

La restauración de Oracle puede recuperar una secuencia vieja. Preparar restauraciones con el servicio aislado, cerrar la fila, reconciliar la secuencia con el registro de aprobaciones externo y emitir una aprobación nueva después de verificar la recuperación. Una rotación fuera del protocolo y un DBA con capacidad de alterar triggers están en la frontera de confianza.

[Arquitectura y secuencia](../security/crypto/ARQUITECTURA-CRIPTOGRAFICA.md) · [Operación](../security/crypto/RUNBOOK-RECUPERACION.md)
