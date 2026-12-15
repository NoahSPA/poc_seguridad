package cl.unijud.poc.shareds.cryptography.transit;

import java.util.function.IntSupplier;

/** Construir en el proceso de mantenimiento con identidad exclusiva de rewrap. */
public final class TransitRewrap {
    private final TransitKeys keys;
    private final IntSupplier active;

    public TransitRewrap(OpenBaoTransit keys, SignedActivation active) {
        this((TransitKeys) keys, (IntSupplier) active);
    }

    TransitRewrap(TransitKeys keys, IntSupplier active) {
        this.keys = keys;
        this.active = active;
    }

    public TransitPayload rewrap(TransitPayload payload) {
        int target = active.getAsInt();
        if (target == payload.kekVersion()) return payload;
        String wrapped = rewrapWrapper(payload.wrappedDek(), payload.kekVersion(), target);
        return new TransitPayload(payload.format(), payload.alias(), target, wrapped, payload.nonce(), payload.ciphertext());
    }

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
