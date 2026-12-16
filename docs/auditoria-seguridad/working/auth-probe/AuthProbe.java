import java.util.*;
import java.time.*;
public class AuthProbe {
    Repo repositorio = new Repo();
    static class Repo {
        boolean allow, deny;
        boolean reglaVigente(byte[] c, byte[] u, String effect, OffsetDateTime time) {
            return effect.equals("DENY") ? deny : allow;
        }
    }
    record ModeloIdentidad(byte[] id, String usuario, List<byte[]> tribunales, Set<String> permisos) {}
    record CausaAbierta(byte[] id, byte[] tribunal, String rit, String tribunalCodigo, String estado, String clasificacion) {}
    OffsetDateTime ahora() { return OffsetDateTime.parse("2026-12-15T12:00:00Z"); }private boolean puedeVer(ModeloIdentidad actor, CausaAbierta causa) {
        if (repositorio.reglaVigente(causa.id(), actor.id(), "DENY", ahora())) {
            return false;
        }
        if (actor.permisos().contains("CAUSA_VISUALIZAR") && cubreTribunal(actor, causa.tribunal())) {
            return true;
        }
        return repositorio.reglaVigente(causa.id(), actor.id(), "ALLOW", ahora());
    }
private boolean cubreTribunal(ModeloIdentidad actor, byte[] tribunal) {
        for (byte[] propio : actor.tribunales()) {
            if (Arrays.equals(propio, tribunal)) {
                return true;
            }
        }
        return false;
    }    public static void main(String[] args) {
        var probe = new AuthProbe();
        byte[] court = {1};
        var reserved = new CausaAbierta(new byte[]{2}, court, "C-1-2026", "T1", "INGRESADA", "RESERVADO");
        var reader = new ModeloIdentidad(new byte[]{3}, "lector", List.of(court), Set.of("CAUSA_VISUALIZAR"));
        if (!probe.puedeVer(reader, reserved)) throw new AssertionError("Behavior changed; reassess");
        System.out.println("PROBE-01 reserved + permission + court + no ALLOW => true; policy violation");
        probe.repositorio.allow = true;
        var noPermission = new ModeloIdentidad(new byte[]{4}, "beneficiario", List.of(), Set.of());
        if (!probe.puedeVer(noPermission, reserved)) throw new AssertionError("Behavior changed; reassess");
        System.out.println("PROBE-02 ALLOW + no functional permission => true; policy violation");
        probe.repositorio.deny = true;
        if (probe.puedeVer(reader, reserved)) throw new AssertionError("DENY did not prevail");
        System.out.println("PROBE-03 matching personal DENY => false; positive control");
    }
}
