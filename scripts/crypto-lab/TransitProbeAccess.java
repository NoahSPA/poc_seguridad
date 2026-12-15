package cl.unijud.poc.shareds.cryptography.transit;

import java.security.MessageDigest;
import java.util.Arrays;

public final class TransitProbeAccess {
    private TransitProbeAccess() {}

    public static boolean roundTrip(OpenBaoTransit transit) {
        var key = transit.generate(1);
        byte[] reopened = null;
        try {
            reopened = transit.unwrap(key.wrapped());
            return MessageDigest.isEqual(key.bytes(), reopened);
        } finally {
            Arrays.fill(key.bytes(), (byte) 0);
            if (reopened != null) Arrays.fill(reopened, (byte) 0);
        }
    }

    public static boolean identityRejected(OpenBaoTransit transit) {
        try {
            transit.latest();
            return false;
        } catch (OpenBaoTransit.TransitFailure failure) {
            return failure.reason() == OpenBaoTransit.Failure.IDENTITY_OR_POLICY;
        }
    }
}
