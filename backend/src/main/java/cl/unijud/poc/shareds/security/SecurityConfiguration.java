package cl.unijud.poc.shareds.security;

import java.time.Clock;
import java.time.Duration;

import cl.unijud.poc.shareds.audit.AuditSession;
import cl.unijud.poc.shareds.audit.AuditTrail;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {
    public static final String SESSION = "/api/v1/sesion";
    public static final String CSRF = "/api/v1/csrf";
    static final String RESERVED_CONTENT = "/api/v1/causas/reservadas/contenido";
    static final String TRANSIT_VERSION = "/api/v1/causas/reservadas/version-documental";
    private static final String SESSION_COOKIE = "__Host-UNIJUD";
    private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; "
            + "script-src 'self'; style-src 'self'; connect-src 'self'; "
            + "base-uri 'self'; form-action 'self'; frame-src 'self' blob:; object-src 'self' blob:; frame-ancestors 'none'; "
            + "require-trusted-types-for 'script'; trusted-types angular angular#bundler";

    /**
     * Propósito: dar un reloj UTC único a identidad, TOTP y vigencia de sesión.
     * Detalle: publica el reloj del sistema en UTC como bean.
     * Observación: no admite un reloj de prueba desde esta configuración.
     */
    @Bean
    Clock identityClock() {
        return Clock.systemUTC();
    }

    /**
     * Propósito: verificar claves con un derivador lento y sal propia.
     * Detalle: construye un codificador PBKDF2 con HMAC-SHA256, sal de 16 bytes y 600000 iteraciones.
     * Observación: el secreto del codificador queda vacío; la sal se genera por hash.
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new Pbkdf2PasswordEncoder("", 16, 600_000,
                Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
    }

    /**
     * Propósito: cargar las cuentas de demostración cuando no hay perfil Oracle.
     * Detalle: delega en DemoIdentity.load con el entorno y el codificador de claves.
     * Observación: si falta un secreto de arranque el proceso no levanta este bean.
     */
    @Bean
    @Profile("!oracle")
    DemoIdentity identities(Environment environment, PasswordEncoder passwordEncoder) {
        return DemoIdentity.load(environment, passwordEncoder);
    }

    /**
     * Propósito: exponer el directorio en memoria de las cuentas de demostración.
     * Detalle: devuelve el UserDetailsService ya cargado por DemoIdentity.
     * Observación: solo existe fuera del perfil Oracle.
     */
    @Bean
    @Profile("!oracle")
    UserDetailsService demoIdentity(DemoIdentity identities) {
        return identities.users();
    }

    /**
     * Propósito: verificar TOTP con las semillas cargadas en memoria.
     * Detalle: devuelve el verificador que DemoIdentity construyó al arrancar.
     * Observación: solo existe fuera del perfil Oracle; no lee la base.
     */
    @Bean
    @Profile("!oracle")
    LoginTotp memoryTotp(DemoIdentity identities) {
        return identities.totp();
    }

    /**
     * Propósito: comprobar el TOTP leyendo la semilla de esa cuenta en Oracle.
     * Detalle: cada ingreso pide una sola semilla al repositorio.
     * Observación: no recibe el mapa de las cuentas de arranque.
     */
    @Bean
    @Profile("oracle")
    LoginTotp oracleTotp(CredencialRepositorio credenciales) {
        return new LoginTotp(credenciales::semilla);
    }

    /**
     * Propósito: exigir clave y TOTP en el mismo intento de ingreso.
     * Detalle: arma un proveedor de contraseña con el directorio y el codificador, y lo envuelve con la comprobación TOTP y el reloj.
     * Observación: un TOTP inválido rechaza el ingreso aunque la clave haya sido correcta.
     */
    @Bean
    AuthenticationProvider loginAuthentication(UserDetailsService users, PasswordEncoder passwordEncoder, LoginTotp totp,
            Clock clock) {
        var passwords = new DaoAuthenticationProvider(users);
        passwords.setPasswordEncoder(passwordEncoder);
        return new MfaAuthenticationProvider(passwords, totp, clock);
    }

    /**
     * Propósito: llevar el registro en memoria de las sesiones abiertas por cuenta.
     * Detalle: crea un AccountSessions vacío para registrar y revocar sesiones.
     * Observación: el mapa no se persiste; un reinicio pierde el índice de sesiones.
     */
    @Bean
    AccountSessions accountSessions() {
        return new AccountSessions();
    }

    /**
     * Propósito: fijar qué rutas exige sesión y cuáles quedan cerradas por defecto.
     * Detalle: permite el arranque público y el login, exige autenticación en el modelo y en las rutas ya existentes, y niega el resto.
     * Observación: el permiso judicial del modelo no se decide aquí; cada request lo vuelve a leer de la base.
     */
    @Bean
    SecurityFilterChain publicLookupSecurity(HttpSecurity http, Clock clock, AccountSessions accounts, AuditTrail audit,
            @Value("${poc.session.max-age:PT8H}") Duration maxAge,
            @Value("${poc.session.idle:PT15M}") Duration idle,
            @Value("${poc.login.max-attempts:20}") int maxAttempts,
            @Value("${unijud.transit.enabled:false}") boolean transitEnabled,
            @Value("${poc.content.max-requests:60}") int maxContentRequests,
            @Value("${poc.csp.report-only:false}") boolean cspReportOnly) throws Exception {
        var lifetime = new SessionLifetime(clock, maxAge, idle);
        return http
                // Define qué rutas son públicas, autenticadas o rechazadas por defecto.
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/main.js", "/styles.css",
                                CSRF).permitAll()
                        .requestMatchers(HttpMethod.POST, SESSION).permitAll()
                        .requestMatchers(HttpMethod.POST, SESSION + "/revocacion").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/posesion/desafio").authenticated()
                        .requestMatchers(request -> transitEnabled && TRANSIT_VERSION.equals(request.getServletPath())
                                && ("GET".equals(request.getMethod()) || "POST".equals(request.getMethod()))).authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/delegaciones",
                                "/api/v1/delegaciones/*/revocacion", "/api/v1/simulacion/grants",
                                "/api/v1/causas/publicas", "/api/v1/causas/reservadas").authenticated()
                        .requestMatchers(HttpMethod.GET, SESSION, "/api/v1/perfil", "/api/v1/causas/publicas").hasRole("CONSULTA")
                        .requestMatchers(HttpMethod.GET, "/api/v1/tribunal").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/tribunal").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/causas/reservadas",
                                "/api/v1/causas/reservadas/contenido/verificacion", RESERVED_CONTENT,
                                "/api/v1/auditoria/eventos", "/api/v1/simulacion", "/api/v1/simulacion/excepcional/contenido").authenticated()
                        .requestMatchers("/api/v1/modelo/**").authenticated()
                        .anyRequest().denyAll())
                // Configura la sesión de servidor, su renovación y sus tiempos de vida.
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixation -> fixation.changeSessionId())
                        .addSessionAuthenticationStrategy((authentication, request, response) -> {
                            var session = request.getSession();
                            lifetime.begin(session);
                            accounts.register(authentication.getName(), session);
                            AuditSession.initialize(session);
                            DevicePossession.initialize(session);
                        }))
                // No guarda solicitudes pendientes para evitar conservar datos innecesarios.
                .requestCache(cache -> cache.disable())
                // Convierte falta de sesión en 401 y falta de permiso en 403, dejando auditoría.
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, denied) -> {
                            audit.record(request, null, AuditTrail.Action.ACCESS_DENIED,
                                    request.getRequestURI(), AuditTrail.Outcome.DENIED, null, "authentication-filter");
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                        })
                        .accessDeniedHandler((request, response, denied) -> {
                            var authentication = org.springframework.security.core.context.SecurityContextHolder
                                    .getContext().getAuthentication();
                            if (authentication != null && authentication.isAuthenticated()) {
                                audit.record(request, authentication, AuditTrail.Action.ACCESS_DENIED,
                                        request.getRequestURI(), AuditTrail.Outcome.DENIED, null, "security-filter");
                            }
                            response.setStatus(HttpStatus.FORBIDDEN.value());
                        }))
                // Procesa el formulario de login y registra éxito o fallo.
                .formLogin(login -> login.loginPage("/").loginProcessingUrl(SESSION)
                        .authenticationDetailsSource(TotpDetails::new)
                        .successHandler((request, response, authentication) -> {
                            audit.record(request, authentication, AuditTrail.Action.SESSION_LOGIN_SUCCEEDED,
                                    request.getRequestURI(), AuditTrail.Outcome.COMPLETED, null, "session-login");
                            response.setStatus(HttpStatus.NO_CONTENT.value());
                        })
                        .failureHandler((request, response, error) -> {
                            audit.record(request, null, AuditTrail.Action.SESSION_LOGIN_FAILED,
                                    request.getRequestURI(), AuditTrail.Outcome.DENIED, null, "session-login");
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                        }))
                // Invalida la sesión, elimina la cookie y registra el logout.
                .logout(logout -> logout.logoutUrl(SESSION + "/logout").deleteCookies(SESSION_COOKIE)
                        .logoutSuccessHandler((request, response, authentication) -> {
                            audit.record(request, authentication, AuditTrail.Action.SESSION_LOGOUT,
                                    request.getRequestURI(), AuditTrail.Outcome.COMPLETED, null, "session-logout");
                            response.setStatus(HttpStatus.NO_CONTENT.value());
                        }))
                // Agrega políticas para el navegador: CSP, referrer y permisos de dispositivos.
                .headers(headers -> {
                    if (cspReportOnly) {
                        headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY + " report-uri /api/v1/security/csp-report"));
                    } else {
                        headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY));
                    }
                    headers.referrerPolicy(referrer -> referrer.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER));
                    headers.permissionsPolicy(permissions -> permissions.policy("camera=(), microphone=(), geolocation=(), payment=()"));
                })
                // Agrega filtros transversales para vigencia, límites, metadatos y correlación.
                .addFilterAfter(lifetime, SecurityContextHolderFilter.class)
                .addFilterBefore(new RequestRateLimit(clock, maxAttempts, "POST", SESSION), UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new RequestRateLimit(clock, maxContentRequests, "GET", RESERVED_CONTENT), AuthorizationFilter.class)
                .addFilterAfter(new RequestRateLimit(clock, maxContentRequests, "GET", TRANSIT_VERSION), AuthorizationFilter.class)
                .addFilterAfter(new RequestRateLimit(clock, maxContentRequests, "POST", TRANSIT_VERSION), AuthorizationFilter.class)
                .addFilterAfter(new RequestRateLimit(clock, maxContentRequests, "GET", RESERVED_CONTENT + "/verificacion"), AuthorizationFilter.class)
                .addFilterAfter(new RequestRateLimit(clock, maxContentRequests, "GET", "/api/v1/simulacion/excepcional/contenido"), AuthorizationFilter.class)
                .addFilterAfter(new RequestRateLimit(clock, maxContentRequests, "POST", "/api/v1/posesion/desafio"), AuthorizationFilter.class)
                .addFilterAfter(new FetchMetadataGuard(), AuthorizationFilter.class)
                .build();
    }
}
