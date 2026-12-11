package cl.unijud.poc.security;

import java.time.Clock;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

import cl.unijud.poc.audit.AuditSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {
    static final String SESSION = "/api/v1/sesion";
    static final String CSRF = "/api/v1/csrf";
    static final String RESERVED_CONTENT = "/api/v1/causas/reservadas/contenido";
    private static final String SESSION_COOKIE = "__Host-UNIJUD";
    private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; "
            + "script-src 'self'; style-src 'self'; connect-src 'self'; "
            + "base-uri 'self'; form-action 'self'; frame-ancestors 'none'; "
            + "require-trusted-types-for 'script'; trusted-types angular angular#bundler";

    @Bean
    Clock identityClock() {
        return Clock.systemUTC();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new Pbkdf2PasswordEncoder("", 16, 600_000,
                Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
    }

    @Bean
    UserDetailsService demoIdentity(Environment environment, PasswordEncoder passwordEncoder) {
        var users = new InMemoryUserDetailsManager();
        var passwords = new HashSet<String>();
        addDemoUser(users, passwords, environment.getProperty("POC_LOGIN_PASSWORD", ""),
                "consulta-demo", "POC_LOGIN_PASSWORD", passwordEncoder);
        var civilPassword = environment.getProperty("POC_RESERVED_CIVIL_PASSWORD");
        if (civilPassword != null) {
            addDemoUser(users, passwords, civilPassword, "lector-civil", "POC_RESERVED_CIVIL_PASSWORD", passwordEncoder);
        }
        var laborPassword = environment.getProperty("POC_RESERVED_LABOR_PASSWORD");
        if (laborPassword != null) {
            addDemoUser(users, passwords, laborPassword, "lector-laboral", "POC_RESERVED_LABOR_PASSWORD", passwordEncoder);
        }
        var auditorPassword = environment.getProperty("POC_AUDITOR_PASSWORD");
        if (auditorPassword != null) {
            addDemoUser(users, passwords, auditorPassword, "auditor-demo", "POC_AUDITOR_PASSWORD", passwordEncoder);
        }
        for (String role : Set.of("ADMIN", "SOPORTE")) {
            String property = "POC_" + role + "_PASSWORD";
            String password = environment.getProperty(property);
            if (password != null) {
                addDemoUser(users, passwords, password, role.toLowerCase(java.util.Locale.ROOT) + "-demo", property, passwordEncoder);
            }
        }
        return users;
    }

    private void addDemoUser(InMemoryUserDetailsManager users, Set<String> passwords, String password,
            String username, String property, PasswordEncoder passwordEncoder) {
        int characters = password.codePointCount(0, password.length());
        if (password.isBlank() || characters < 15 || characters > 128) {
            throw new IllegalStateException("Define una clave sintética de 15 a 128 caracteres mediante " + property + ".");
        }
        if (!passwords.add(password)) {
            throw new IllegalStateException("Usa una clave sintética distinta para cada cuenta de prueba.");
        }
        users.createUser(User.withUsername(username)
                .password(passwordEncoder.encode(password))
                .roles("CONSULTA")
                .build());
    }

    @Bean
    AccountSessions accountSessions() {
        return new AccountSessions();
    }

    @Bean
    SecurityFilterChain publicLookupSecurity(HttpSecurity http, Clock clock, AccountSessions accounts,
            @Value("${poc.session.max-age:PT8H}") Duration maxAge,
            @Value("${poc.session.idle:PT15M}") Duration idle,
            @Value("${poc.login.max-attempts:20}") int maxAttempts,
            @Value("${poc.content.max-requests:60}") int maxContentRequests) throws Exception {
        var lifetime = new SessionLifetime(clock, maxAge, idle);
        return http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/main.js", "/styles.css",
                                CSRF).permitAll()
                        .requestMatchers(HttpMethod.POST, SESSION).permitAll()
                        .requestMatchers(HttpMethod.POST, SESSION + "/revocacion").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/posesion/desafio").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/delegaciones",
                                "/api/v1/delegaciones/*/revocacion", "/api/v1/simulacion/grants").authenticated()
                        .requestMatchers(HttpMethod.GET, SESSION, "/api/v1/causas/publicas").hasRole("CONSULTA")
                        .requestMatchers(HttpMethod.GET, "/api/v1/causas/reservadas",
                                "/api/v1/causas/reservadas/contenido/verificacion", RESERVED_CONTENT,
                                "/api/v1/auditoria/eventos", "/api/v1/simulacion", "/api/v1/simulacion/excepcional/contenido").authenticated()
                        .anyRequest().denyAll())
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixation -> fixation.changeSessionId())
                        .addSessionAuthenticationStrategy((authentication, request, response) -> {
                            var session = request.getSession();
                            lifetime.begin(session);
                            accounts.register(authentication.getName(), session);
                            AuditSession.initialize(session);
                            DevicePossession.initialize(session);
                        }))
                .requestCache(cache -> cache.disable())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((request, response, denied) -> response.setStatus(HttpStatus.FORBIDDEN.value())))
                .formLogin(login -> login.loginPage("/").loginProcessingUrl(SESSION)
                        .successHandler((request, response, authentication) -> response.setStatus(HttpStatus.NO_CONTENT.value()))
                        .failureHandler((request, response, error) -> response.setStatus(HttpStatus.UNAUTHORIZED.value())))
                .logout(logout -> logout.logoutUrl(SESSION + "/logout").deleteCookies(SESSION_COOKIE)
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY)))
                .addFilterAfter(lifetime, SecurityContextHolderFilter.class)
                .addFilterBefore(new RequestRateLimit(clock, maxAttempts, "POST", SESSION), UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new RequestRateLimit(clock, maxContentRequests, "GET", RESERVED_CONTENT), AuthorizationFilter.class)
                .addFilterAfter(new RequestRateLimit(clock, maxContentRequests, "GET", RESERVED_CONTENT + "/verificacion"), AuthorizationFilter.class)
                .addFilterAfter(new RequestRateLimit(clock, maxContentRequests, "GET", "/api/v1/simulacion/excepcional/contenido"), AuthorizationFilter.class)
                .addFilterAfter(new RequestRateLimit(clock, maxContentRequests, "POST", "/api/v1/posesion/desafio"), AuthorizationFilter.class)
                .build();
    }
}
