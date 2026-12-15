package cl.unijud.poc.shareds.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

final class TotpDetails extends WebAuthenticationDetails {
    private final String code;

    TotpDetails(HttpServletRequest request) {
        super(request);
        String presented = request.getParameter("otp");
        this.code = presented == null ? "" : presented;
    }

    String code() {
        return code;
    }
}
