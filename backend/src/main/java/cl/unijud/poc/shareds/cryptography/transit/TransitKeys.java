package cl.unijud.poc.shareds.cryptography.transit;

interface TransitKeys {
    // La propiedad del arreglo se transfiere al consumidor, que lo limpia al terminar.
    record DataKey(byte[] bytes, String wrapped) {
        /**
         * Propósito: evitar que una DEK en claro o su envoltura aparezcan en registros o depuración.
         * Detalle: devuelve una representación fija redactada, sin bytes ni texto de la envoltura.
         * Observación: no limpia el arreglo; el consumidor sigue siendo responsable de borrar la DEK.
         */
        @Override public String toString() { return "DataKey[redacted]"; }
    }

    /**
     * Propósito: obtener la versión de KEK más reciente publicada por el gestor de claves.
     * Detalle: el proveedor consulta el estado remoto y devuelve la versión observada o falla cerrado.
     * Observación: no exporta la KEK; solo informa el número de versión vigente.
     */
    int latest();

    /**
     * Propósito: generar una DEK nueva envuelta bajo la versión de KEK ya aprobada.
     * Detalle: pide al gestor una clave de datos y devuelve los bytes en claro junto con la envoltura versionada.
     * Observación: el consumidor debe limpiar los bytes; la KEK no sale del gestor.
     */
    DataKey generate(int approvedVersion);

    /**
     * Propósito: recuperar una DEK a partir de su envoltura Transit para un descifrado autorizado.
     * Detalle: envía la envoltura al gestor y devuelve los bytes de la clave de datos.
     * Observación: el arreglo pertenece al llamador, que debe limpiarlo al terminar.
     */
    byte[] unwrap(String wrapped);

    /**
     * Propósito: reenvolver una DEK hacia una versión de KEK destino sin devolver material en claro.
     * Detalle: pide al gestor la nueva envoltura y devuelve solo el texto versionado resultante.
     * Observación: no entrega la DEK; un destino inválido o una respuesta incompatible falla cerrado.
     */
    String rewrap(String wrapped, int target);
}
