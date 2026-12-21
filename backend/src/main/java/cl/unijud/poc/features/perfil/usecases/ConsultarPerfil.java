package cl.unijud.poc.features.perfil.usecases;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import cl.unijud.poc.features.perfil.repositories.PerfilRepository;
import cl.unijud.poc.features.perfil.repositories.PerfilRepository.Assignment;
import org.springframework.stereotype.Service;

@Service
public class ConsultarPerfil {
    private final PerfilRepository profiles;
    private static final Map<String, IdentityData> IDENTITY_DATA = Map.ofEntries(
            Map.entry("consulta-demo", new IdentityData("Amparo Valdés Rojas", "chilena")),
            Map.entry("lector-civil", new IdentityData("Bruno Kovač Marin", "croata")),
            Map.entry("lector-laboral", new IdentityData("Camila Okafor Silva", "nigeriana")),
            Map.entry("auditor-demo", new IdentityData("Diego Tanaka Fuentes", "japonesa")),
            Map.entry("admin-demo", new IdentityData("Elena Petrescu León", "rumana")),
            Map.entry("soporte-demo", new IdentityData("Félix Haddad Muñoz", "libanesa")),
            Map.entry("seguridad-demo", new IdentityData("Gabriela Ndlovu Pérez", "sudafricana")),
            Map.entry("tribunal-demo", new IdentityData("Hugo Ibrahim Soto", "egipcia")),
            Map.entry("ingresador-demo", new IdentityData("Inés Kowalski Vera", "polaca")),
            Map.entry("tramitador-demo", new IdentityData("Julián Mensah Castro", "ghanesa"))
    );

    /**
     * Propósito: preparar la consulta de perfil con su repositorio.
     * Detalle: recibe la dependencia de perfiles y la conserva para resolver el catálogo vigente por usuario.
     * Observación: no ejecuta lecturas durante la construcción.
     */
    public ConsultarPerfil(PerfilRepository profiles) {
        this.profiles = profiles;
    }

    /**
     * Propósito: describir la cuenta con el rol y los permisos del modelo cuando esa base existe.
     * Detalle: si hay tabla usuario, arma la vista con el rol abierto y los códigos de ROL_PERMISO. Si no, conserva la lectura histórica.
     * Observación: la lectura histórica solo corre cuando el modelo no está en esa base.
     */
    public View execute(String username) {
        IdentityData identity = IDENTITY_DATA.getOrDefault(username, new IdentityData("Usuario de prueba", "no informada"));
        if (profiles.modeloPresente()) {
            Assignment cuenta = profiles.modelo(username).orElse(null);
            String rol = cuenta == null ? "SIN_ROL" : cuenta.rol();
            String tribunal = cuenta == null ? null : cuenta.tribunal();
            List<Permission> permisos = profiles.permisosModelo(username).stream()
                    .map(codigo -> new Permission(codigo, tribunal == null ? "Global" : "Tribunal " + tribunal, "Vigente"))
                    .toList();
            if (permisos.isEmpty()) {
                permisos = List.of(new Permission("Sin permiso vigente", "Modelo", "Cerrado"));
            }
            return new View(username, identity.nombre(), identity.nacionalidad(), rol, tribunal,
                    "Permisos vigentes leídos de ROL_PERMISO.", permisos);
        }
        Assignment judicial = profiles.judicial(username).orElse(null);
        Assignment simulation = profiles.simulation(username).orElse(null);
        boolean auditor = profiles.auditor(username);
        String tribunal = judicial != null ? judicial.tribunal() : simulation == null ? null : simulation.tribunal();
        return new View(username, identity.nombre(), identity.nacionalidad(), role(judicial, simulation, auditor), tribunal,
                purpose(judicial, simulation, auditor), permissions(judicial, simulation, auditor));
    }

    /**
     * Propósito: combinar los roles judicial, de simulación y auditor en una descripción visible.
     * Detalle: agrega asignaciones presentes, incorpora AUDITOR cuando corresponde y usa CONSULTA como fallback.
     * Observación: el texto es informativo y no constituye una decisión de autorización.
     */
    private static String role(Assignment judicial, Assignment simulation, boolean auditor) {
        var roles = new ArrayList<String>();
        if (judicial != null) {
            roles.add(judicial.rol());
        }
        if (simulation != null) {
            roles.add(simulation.rol());
        }
        if (auditor) {
            roles.add("AUDITOR");
        }
        if (roles.isEmpty()) {
            roles.add("CONSULTA");
        }
        return String.join(" · ", roles);
    }

    /**
     * Propósito: explicar el propósito operativo de los perfiles vigentes.
     * Detalle: traduce cada rol a una descripción y concatena las capacidades de los perfiles presentes.
     * Observación: no incluye contenido de causas ni permite inferir permisos no asignados.
     */
    private static String purpose(Assignment judicial, Assignment simulation, boolean auditor) {
        var parts = new ArrayList<String>();
        if (judicial != null) {
            parts.add(switch (judicial.rol()) {
                case "LECTOR_RESERVADO" -> "Lee causas reservadas de su tribunal, registra causas reservadas de ese tribunal y puede delegar esa lectura.";
                case "CONSULTA" -> "Consulta causas públicas, registra causas públicas de su tribunal y puede recibir lectura reservada delegada.";
                case "ADMIN_PERMISOS" -> "Su rol judicial no autoriza lectura reservada.";
                default -> "Perfil judicial sin permiso adicional.";
            });
        }
        if (simulation != null) {
            parts.add(switch (simulation.rol()) {
                case "ADMIN_PERMISOS" -> "Administra permisos excepcionales. No lee contenido reservado.";
                case "SOPORTE" -> "Revisa el ejemplo sintético y el adjunto excepcional con un permiso vigente.";
                default -> "Perfil de simulación sin permiso adicional.";
            });
        }
        if (auditor) {
            parts.add("Pesquisa la bitácora forense. No lee contenido reservado.");
        }
        if (parts.isEmpty()) {
            return "Consulta causas públicas con la sesión autenticada.";
        }
        return String.join(" ", parts);
    }

    /**
     * Propósito: construir la lista visible de capacidades asociadas al perfil.
     * Detalle: agrega permisos base y específicos según rol judicial, auditoría y simulación, y devuelve una lista inmutable.
     * Observación: la lista sirve para presentación; la autorización efectiva se recalcula en cada endpoint.
     */
    private static List<Permission> permissions(Assignment judicial, Assignment simulation, boolean auditor) {
        var rows = new ArrayList<Permission>();
        rows.add(new Permission("Consulta pública", "Catálogo sintético", "Vigente"));
        if (judicial != null && "LECTOR_RESERVADO".equals(judicial.rol())) {
            String court = "Tribunal " + judicial.tribunal();
            rows.add(new Permission("Alta de causa reservada", court, "Vigente"));
            rows.add(new Permission("Lectura reservada", court, "Vigente"));
            rows.add(new Permission("Verificar documento", court, "Vigente"));
            rows.add(new Permission("Descargar documento", court + ", con prueba de posesión", "Vigente"));
            rows.add(new Permission("Delegar lectura", "Consulta del mismo tribunal", "Vigente"));
            rows.add(new Permission("Revocar delegación", "Permisos otorgados por esta cuenta", "Vigente"));
        } else if (judicial != null && "CONSULTA".equals(judicial.rol())) {
            rows.add(new Permission("Alta de causa pública", "Tribunal " + judicial.tribunal(), "Vigente"));
            rows.add(new Permission("Lectura reservada",
                    "Tribunal " + judicial.tribunal() + ", solo con delegación vigente", "Condicionado"));
        }
        if (auditor) {
            rows.add(new Permission("Pesquisa de auditoría", "Bitácora forense", "Vigente"));
        }
        if (simulation != null && "ADMIN_PERMISOS".equals(simulation.rol())) {
            rows.add(new Permission("Conceder acceso excepcional", "Soporte del tribunal " + simulation.tribunal(), "Vigente"));
            rows.add(new Permission("Revocar sesiones", "Cuentas de prueba", "Vigente"));
        }
        if (simulation != null && "SOPORTE".equals(simulation.rol())) {
            rows.add(new Permission("Simulación", "Ejemplo sintético", "Vigente"));
            rows.add(new Permission("Descarga excepcional", "Causa con permiso vigente y prueba de posesión", "Condicionado"));
        }
        return List.copyOf(rows);
    }

    private record IdentityData(String nombre, String nacionalidad) {}

    public record View(String usuario, String nombre, String nacionalidad, String rol, String tribunal,
                       String proposito, List<Permission> permisos) {}

    public record Permission(String nombre, String alcance, String estado) {}
}
