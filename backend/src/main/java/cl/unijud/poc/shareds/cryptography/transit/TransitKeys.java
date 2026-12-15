package cl.unijud.poc.shareds.cryptography.transit;

interface TransitKeys {
    // La propiedad del arreglo se transfiere al consumidor, que lo limpia al terminar.
    record DataKey(byte[] bytes, String wrapped) {
        @Override public String toString() { return "DataKey[redacted]"; }
    }

    int latest();
    DataKey generate(int approvedVersion);
    byte[] unwrap(String wrapped);
    String rewrap(String wrapped, int target);
}
