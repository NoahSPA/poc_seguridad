package cl.unijud.poc.shareds.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

final class TotpDetails extends WebAuthenticationDetails {
    private final String code;

    /**
     * Propósito: capturar el código TOTP enviado en el formulario de ingreso.
     * Detalle: conserva los detalles web habituales y lee el parámetro otp, usando cadena vacía si falta.
     * Observación: no valida el código; solo lo retiene para el proveedor de autenticación.
     */
    TotpDetails(HttpServletRequest request) {
        super(request);
        String presented = request.getParameter("otp");
        this.code = presented == null ? "" : presented;
    }

    /**
     * Propósito: entregar el código TOTP capturado en el ingreso.
     * Detalle: devuelve el valor leído del parámetro otp o la cadena vacía.
     * Observación: no borra el código de memoria después de leerlo.
     */
    String code() {
        return code;
    }
}
