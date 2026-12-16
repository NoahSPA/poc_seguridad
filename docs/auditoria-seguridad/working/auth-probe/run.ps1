$ErrorActionPreference = 'Stop'
$source = Join-Path $PSScriptRoot '../../../../backend/src/main/java/cl/unijud/poc/features/modelo/ModeloServicio.java'
$text = Get-Content -Raw $source
function Extract-Method([string]$signature) {
    $start = $text.IndexOf($signature)
    if ($start -lt 0) { throw "Método ausente: $signature" }
    $open = $text.IndexOf('{', $start)
    $depth = 1; $end = $open + 1
    while ($depth -gt 0) {
        if ($text[$end] -eq '{') { $depth++ }
        if ($text[$end] -eq '}') { $depth-- }
        $end++
    }
    return $text.Substring($start, $end - $start)
}
$methods = (Extract-Method 'private boolean puedeVer(') + "`n" + (Extract-Method 'private boolean cubreTribunal(')
$prefix = @'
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
    OffsetDateTime ahora() { return OffsetDateTime.parse("2026-12-15T12:00:00Z"); }
'@
$suffix = @'
    public static void main(String[] args) {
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
'@
Set-Content -LiteralPath (Join-Path $PSScriptRoot 'AuthProbe.java') -Value ($prefix + $methods + $suffix) -Encoding utf8
$java = Join-Path $PSScriptRoot '../../../../.tools/jdk-25.0.5.1+2/bin/java.exe'
"UTC: $([DateTime]::UtcNow.ToString('o'))"
"Source SHA256: $((Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash)"
& $java (Join-Path $PSScriptRoot 'AuthProbe.java')
if ($LASTEXITCODE -ne 0) { throw 'Probe falló' }
