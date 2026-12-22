package cl.unijud.poc.shareds.api;

import java.util.List;

import cl.unijud.poc.shareds.security.SecurityConfiguration;

/**
 * Propósito: incluir las rutas que existen en el filtro de seguridad y no en un controlador MVC.
 * Detalle: publica el login, el logout y los estáticos a partir de las constantes ya usadas por SecurityConfiguration.
 * Observación: no copia patrones sueltos del código; si cambia la constante SESSION, estas filas cambian con ella.
 */
public final class SecurityRouteSupplement {
    /**
     * Propósito: impedir instancias de un complemento estático de rutas de seguridad.
     * Detalle: mantiene el constructor inaccesible para que solo se use routes.
     * Observación: la clase no consulta el filtro en tiempo de ejecución.
     */
    private SecurityRouteSupplement() {
    }

    /**
     * Propósito: devolver el complemento fijo del filtro para el contraste.
     * Detalle: arma POST de sesión y logout más los cuatro GET públicos del mismo origen.
     * Observación: no representa autorización de negocio; el inventario aprobado sigue siendo quien declara el permiso.
     */
    public static List<RuntimeRoute> routes() {
        return List.of(
                route("POST", SecurityConfiguration.SESSION, "formLogin"),
                route("POST", SecurityConfiguration.SESSION + "/logout", "logout"),
                route("GET", "/", "staticIndex"),
                route("GET", "/index.html", "staticIndex"),
                route("GET", "/main.js", "staticScript"),
                route("GET", "/styles.css", "staticStyle"));
    }

    /**
     * Propósito: construir una fila cuyo origen sea el filtro y no un controlador.
     * Detalle: normaliza la ruta y deja consumes y produces vacíos.
     * Observación: el CSRF también lo sirve SessionController; el comparador avisa si la clave queda duplicada.
     */
    private static RuntimeRoute route(String method, String path, String javaMethod) {
        return new RuntimeRoute(method, ApiRouteNormalizer.path(path), "SecurityConfiguration", javaMethod, "", "",
                "SecurityFilterChain");
    }
}
