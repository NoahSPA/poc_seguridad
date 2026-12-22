package cl.unijud.poc.shareds.cryptography.transit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class OracleActivationFenceTest {
    private final Instant expiry = Instant.now().plusSeconds(60);
    private final SignedActivation.Approval approved = new SignedActivation.Approval("a".repeat(64), 2, 1, expiry);

    /**
     * Propósito: aceptar solo un pin activo que coincide exactamente con la aprobación.
     * Detalle: exige éxito con estado, secuencia, digest, versión y caducidad iguales, y fallo si cualquiera cambia.
     * Observación: no consulta Oracle; solo evalúa el pin en memoria.
     */
    @Test
    void onlyExactActiveApprovalMatchesPin() {
        assertDoesNotThrow(() -> pin("ACTIVE", 2, approved.digest(), 1, expiry).require(approved));
        assertThrows(IllegalStateException.class, () -> pin("CLOSED", 2, approved.digest(), 1, expiry).require(approved));
        assertThrows(IllegalStateException.class, () -> pin("ACTIVE", 3, approved.digest(), 1, expiry).require(approved));
        assertThrows(IllegalStateException.class, () -> pin("ACTIVE", 2, "b".repeat(64), 1, expiry).require(approved));
        assertThrows(IllegalStateException.class, () -> pin("ACTIVE", 2, approved.digest(), 2, expiry).require(approved));
        assertThrows(IllegalStateException.class,
                () -> pin("ACTIVE", 2, approved.digest(), 1, expiry.plusSeconds(1)).require(approved));
    }

    /**
     * Propósito: rechazar una aprobación que coincide pero ya caducó.
     * Detalle: arma un pin y una aprobación con caducidad pasada y espera el fallo de estado.
     * Observación: la coincidencia de digest no basta si el plazo venció.
     */
    @Test
    void matchingButExpiredApprovalFails() {
        Instant expired = Instant.now().minusSeconds(1);
        var prior = new SignedActivation.Approval(approved.digest(), 2, 1, expired);
        assertThrows(IllegalStateException.class, () -> pin("ACTIVE", 2, approved.digest(), 1, expired).require(prior));
    }

    /**
     * Propósito: interrumpir una operación pendiente si cambia la aprobación aunque la versión KEK se mantenga.
     * Detalle: acepta la misma aprobación y versión, y falla si cambia el digest o la versión activa.
     * Observación: no reanuda la operación interrumpida.
     */
    @Test
    void replacementWithSameKekVersionInterruptsPendingOperation() {
        OracleActivationFence.requireSame(approved, approved, 1);
        var replaced = new SignedActivation.Approval("b".repeat(64), 3, 1, expiry);
        assertThrows(IllegalStateException.class, () -> OracleActivationFence.requireSame(approved, replaced, 1));
        assertThrows(IllegalStateException.class, () -> OracleActivationFence.requireSame(approved, approved, 2));
    }

    /**
     * Propósito: construir un pin de activación sintético para las aserciones.
     * Detalle: copia estado, secuencia, digest, versión y caducidad al tipo del cerrojo.
     * Observación: no lee la fila de Oracle.
     */
    private static OracleActivationFence.Pin pin(String state, long sequence, String digest, int version, Instant expiresAt) {
        return new OracleActivationFence.Pin(state, sequence, digest, version, expiresAt);
    }
}
