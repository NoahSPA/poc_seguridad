package cl.unijud.poc.shareds.audit;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AuditTrail {
    private static final Logger LOG = LoggerFactory.getLogger(AuditTrail.class);
    private static final Pattern AGENT_VERSION = Pattern.compile("(?:Edg|Chrome|Firefox|Version|curl|Java)/[0-9]{1,4}(?:\\.[0-9]{1,4}){0,3}");
    private final AuditStorage storage;
    private final JdbcClient judicial;
    private final Clock clock;

    AuditTrail(JdbcClient judicial, Clock clock, AuditStorage storage) {
        this.judicial = judicial;
        this.clock = clock;
        this.storage = storage;
    }

    public boolean record(HttpServletRequest request, Authentication authentication, Action action, String resource,
            Outcome outcome, UUID decisionId, String policyVersion) {
        return record(request, authentication, action, resource, outcome, decisionId, policyVersion, null);
    }

    public boolean record(HttpServletRequest request, Authentication authentication, Action action, String resource,
            Outcome outcome, UUID decisionId, String policyVersion, UUID delegationId) {
        if (!storage.writableConfigured()) {
            return false;
        }
        UUID sessionReference = sessionReference(request);
        if (sessionReference == null || !(request.getAttribute(RequestCorrelation.REQUEST_ID) instanceof UUID requestId)) {
            return false;
        }
        try {
            String device = judicial.sql("SELECT referencia FROM dispositivo_auditoria_sintetico WHERE usuario = :user")
                    .param("user", authentication.getName()).query(String.class).optional().orElse(null);
            String insert = storage.usesOracle() ? """
                            INSERT INTO evento_auditoria
                                (id, ocurrido_en, solicitud_id, usuario, sesion_ref, accion, recurso, resultado,
                                 decision_id, politica, ip, agente, dispositivo_ref, delegacion_id)
                            VALUES (:id,:time,:request,:user,:session,:action,:resource,:outcome,
                                    :decision,:policy,:ip,:agent,:device,:delegation)
                            """ : """
                            INSERT INTO evento_auditoria
                                (id, ocurrido_en, solicitud_id, usuario, sesion_ref, accion, recurso, resultado,
                                 decision_id, politica, ip, agente, dispositivo_ref, delegacion_id)
                            SELECT :id, :time, :request, :user, :session, :action, :resource, :outcome,
                                   :decision, :policy, :ip, :agent, :device, :delegation
                            WHERE EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.SETTINGS
                                WHERE SETTING_NAME = 'WRITE_DELAY' AND SETTING_VALUE = '0')
                              AND NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.SETTINGS
                                WHERE SETTING_NAME = 'WRITE_DELAY' AND SETTING_VALUE <> '0')
                            """;
            return storage.writer().sql(insert)
                    .param("id", databaseId(UUID.randomUUID())).param("time", clock.instant().atOffset(ZoneOffset.UTC))
                    .param("request", databaseId(requestId)).param("user", authentication.getName()).param("session", databaseId(sessionReference))
                    .param("action", action.name()).param("resource", resource).param("outcome", outcome.name())
                    .param("decision", databaseId(decisionId)).param("policy", policyVersion).param("ip", request.getRemoteAddr())
                    .param("agent", normalizedAgent(request.getHeader("User-Agent"))).param("device", device)
                    .param("delegation", databaseId(delegationId))
                    .update() == 1;
        } catch (DataAccessException unavailable) {
            LOG.warn("No se pudo confirmar el registro de auditoría.");
            return false;
        }
    }

    private Object databaseId(UUID value) {
        return storage.usesOracle() && value != null ? value.toString() : value;
    }

    private static UUID sessionReference(HttpServletRequest request) {
        try {
            var session = request.getSession(false);
            return session == null ? null : (UUID) session.getAttribute(AuditSession.REFERENCE);
        } catch (IllegalStateException invalidated) {
            return null;
        }
    }

    private static String normalizedAgent(String userAgent) {
        if (userAgent == null) {
            return null;
        }
        var version = AGENT_VERSION.matcher(userAgent.substring(0, Math.min(512, userAgent.length())));
        return version.find() ? version.group() : "otro";
    }

    public boolean maySearch(String username) {
        return judicial.sql("SELECT EXISTS (SELECT 1 FROM perfil_auditor WHERE usuario = :user)")
                .param("user", username).query(Boolean.class).single();
    }

    public List<Event> search(Filter filter) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, ocurrido_en, solicitud_id, usuario, sesion_ref, accion, recurso, resultado, decision_id,
                       politica, ip, agente, dispositivo_ref, delegacion_id FROM evento_auditoria WHERE 1=1
                """);
        Map<String, Object> parameters = new LinkedHashMap<>();
        addFilter(sql, parameters, "usuario = :user", "user", filter.user());
        addFilter(sql, parameters, "ocurrido_en >= :from", "from", toOffset(filter.from()));
        addFilter(sql, parameters, "ocurrido_en < :until", "until", toOffset(filter.until()));
        addFilter(sql, parameters, "ip = :ip", "ip", filter.ip());
        addFilter(sql, parameters, "dispositivo_ref = :device", "device", filter.device());
        addFilter(sql, parameters, "accion = :action", "action", filter.action());
        addFilter(sql, parameters, "resultado = :outcome", "outcome", filter.outcome());
        sql.append(" ORDER BY ocurrido_en DESC, id DESC OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY");
        return storage.reader().sql(sql.toString()).params(parameters).param("limit", filter.limit()).param("offset", filter.offset())
                .query((row, index) -> new Event(row.getObject("id", UUID.class),
                        row.getObject("ocurrido_en", OffsetDateTime.class).toInstant(), row.getObject("solicitud_id", UUID.class),
                        row.getString("usuario"), row.getObject("sesion_ref", UUID.class), row.getString("accion"),
                        row.getString("recurso"), row.getString("resultado"), row.getObject("decision_id", UUID.class),
                        row.getString("politica"), row.getString("ip"), row.getString("agente"), row.getString("dispositivo_ref"),
                        row.getObject("delegacion_id", UUID.class)))
                .list();
    }

    private static OffsetDateTime toOffset(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }

    private static void addFilter(StringBuilder sql, Map<String, Object> parameters, String condition, String name, Object value) {
        if (value != null) {
            sql.append(" AND ").append(condition);
            parameters.put(name, value);
        }
    }

    public enum Action { RESERVED_CONTENT_ACCESS, RESERVED_CONTENT_WRITE, AUDIT_QUERY_EXECUTED, GRANT_CREATED, GRANT_REVOKED, EXCEPTIONAL_ACCESS_GRANTED, SIMULATION_ACCESS, PUBLIC_CASE_CREATED, RESERVED_CASE_CREATED }

    public enum Outcome { RELEASE_AUTHORIZED, WRITE_AUTHORIZED, COMPLETED, DENIED, UNAVAILABLE }

    public record Filter(String user, Instant from, Instant until, String ip, String device, String action, String outcome,
            int offset, int limit) {}

    public record Event(UUID id, Instant ocurridoEn, UUID solicitudId, String usuario, UUID sesionRef, String accion,
            String recurso, String resultado, UUID decisionId, String politica, String ip, String agente, String dispositivoRef,
            UUID delegacionId) {}
}
