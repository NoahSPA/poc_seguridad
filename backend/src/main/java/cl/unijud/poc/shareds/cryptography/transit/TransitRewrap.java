package cl.unijud.poc.shareds.cryptography.transit;

import java.util.function.IntSupplier;

/** Construir en el proceso de mantenimiento con identidad exclusiva de rewrap. */
public final class TransitRewrap {
    private final TransitKeys keys;
    private final IntSupplier active;

    /**
     * Propósito: construir el reenvoltorio de mantenimiento con el cliente OpenBao y la activación firmada.
     * Detalle: delega en el constructor interno usando el cliente como proveedor de claves y la activación como versión activa.
     * Observación: debe usarse solo con la identidad exclusiva de rewrap; no cifra documentos.
     */
    public TransitRewrap(OpenBaoTransit keys, SignedActivation active) {
        this((TransitKeys) keys, (IntSupplier) active);
    }

    /**
     * Propósito: permitir pruebas o ensamblajes con un proveedor de claves y una fuente de versión inyectables.
     * Detalle: conserva las operaciones Transit y el suministro de la versión activa aprobada.
     * Observación: no consulta OpenBao durante la construcción.
     */
    TransitRewrap(TransitKeys keys, IntSupplier active) {
        this.keys = keys;
        this.active = active;
    }

    /**
     * Propósito: actualizar la envoltura de un payload hacia la versión de KEK activa sin cambiar nonce ni ciphertext.
     * Detalle: lee la versión destino, devuelve el mismo payload si ya coincide y, si no, reenvuelve la DEK y reconstruye el sobre.
     * Observación: el ciphertext permanece intacto; un destino inesperado falla cerrado.
     */
    public TransitPayload rewrap(TransitPayload payload) {
        int target = active.getAsInt();
        if (target == payload.kekVersion()) return payload;
        String wrapped = rewrapWrapper(payload.wrappedDek(), payload.kekVersion(), target);
        return new TransitPayload(payload.format(), payload.alias(), target, wrapped, payload.nonce(), payload.ciphertext());
    }

    /**
     * Propósito: reenvolver solo la DEK cuando origen y destino son versiones válidas y no regresivas.
     * Detalle: rechaza destino menor o envoltura inválida, devuelve el original si la versión ya coincide, pide el rewrap y revalida versión activa y formato.
     * Observación: no devuelve la DEK en claro; un destino distinto al aprobado cierra la operación.
     */
    String rewrapWrapper(String original, int version, int target) {
        if (target < version || !TransitPayload.validWrapper(original, version)) {
            throw new IllegalStateException("Origen o destino de rewrap inválido.");
        }
        if (target == version) return original;
        String wrapped = keys.rewrap(original, target);
        if (active.getAsInt() != target || !TransitPayload.validWrapper(wrapped, target)) {
            throw new IllegalStateException("Destino de rewrap inesperado.");
        }
        return wrapped;
    }
}
