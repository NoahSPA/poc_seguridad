package cl.unijud.poc.shareds.audit;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.core.env.Environment;

@Service
public class AuditTrail {
    private static final Logger LOG = LoggerFactory.getLogger(AuditTrail.class);
    private final AuditStorage storage;
    private final JdbcClient judicial;
    private final Clock clock;
    private final Environment environment;

    AuditTrail(JdbcClient judicial, Clock clock, AuditStorage storage, Environment environment) {
        this.judicial = judicial;
        this.clock = clock;
        this.storage = storage;
        this.environment = environment;
    }

    public boolean record(HttpServletRequest request, Authentication authentication, Action action, String resource,
            Outcome outcome, UUID decisionId, String policyVersion) {
        return record(request, authentication, action, resource, outcome, decisionId, policyVersion, null);
    }

    /**
     * Propósito: dejar el evento en la bitácora del modelo 1.0 antes de confirmar la operación.
     * Detalle: exige sesión y correlación, traduce el resultado al catálogo PERMIT/DENY/ERROR e inserta una fila con hash propio.
     * Observación: no guarda IP, agente ni RIT. El identificador de delegación, si viene, ocupa decision_id. Si la inserción falla, responde falso.
     */
    public boolean record(HttpServletRequest request, Authentication authentication, Action action, String resource,
            Outcome outcome, UUID decisionId, String policyVersion, UUID delegationId) {
        if (!storage.writableConfigured() || Boolean.parseBoolean(environment.getProperty("poc.audit.force-failure", "false"))) {
            return false;
        }
        UUID sessionReference = sessionReference(request);
        if ((sessionReference == null && action != Action.ACCESS_DENIED && action != Action.SESSION_LOGIN_FAILED
                && action != Action.SESSION_LOGOUT)
                || !(request.getAttribute(RequestCorrelation.REQUEST_ID) instanceof UUID requestId)) {
            return false;
        }
        try {
            UUID eventId = UUID.randomUUID();
            UUID linked = delegationId != null ? delegationId : decisionId;
            String storedOutcome = storedOutcome(outcome);
            String motivo = motivo(outcome, policyVersion);
            OffsetDateTime when = clock.instant().atOffset(ZoneOffset.UTC);
            byte[] hash = hash(eventId, requestId, action.name(), storedOutcome, when.toInstant());
            String insert = """
                            INSERT INTO auditoria_seguridad
                                (id_evento, correlacion, decision_id, actor, id_recurso, accion, resultado, motivo,
                                 ocurrido_en, hash_propio, ip_origen, agente, dispositivo_ref)
                            VALUES (:id,:request,:decision,:actor,:resource,:action,:outcome,:motivo,
                                    :time,:hash,:ip,:agent,:device)
                            """;
            return storage.writer().sql(insert)
                    .param("id", databaseId(eventId))
                    .param("request", databaseId(requestId))
                    .param("decision", databaseId(linked))
                    .param("actor", databaseId(authentication == null ? null : actorId(authentication.getName())))
                    .param("resource", databaseId(resourceId(resource)))
                    .param("action", action.name())
                    .param("outcome", storedOutcome)
                    .param("motivo", motivo)
                    .param("time", when)
                    .param("hash", hash)
                    .param("ip", safe(request.getRemoteAddr(), 45))
                    .param("agent", safe(request.getHeader("User-Agent"), 256))
                    .param("device", safe(request.getHeader("X-Device-Reference"), 128))
                    .update() == 1;
        } catch (DataAccessException unavailable) {
            LOG.warn("No se pudo confirmar el registro de auditoría.");
            return false;
        }
    }

    private static UUID sessionReference(HttpServletRequest request) {
        try {
            var session = request.getSession(false);
            return session == null ? null : (UUID) session.getAttribute(AuditSession.REFERENCE);
        } catch (IllegalStateException invalidated) {
            return null;
        }
    }

    /**
     * Propósito: dejar la pesquisa solo en quien tiene el permiso de auditoría vigente.
     * Detalle: si la consulta al modelo responde, exige AUDITORIA_CONSULTAR; si la tabla no existe, usa el perfil histórico.
     * Observación: un error de la tabla nueva no abre la pesquisa. El perfil histórico sigue cubriendo la suite anterior.
     */
    public boolean maySearch(String username) {
        try {
            Number asignados = judicial.sql("""
                    SELECT COUNT(*)
                    FROM usuario u
                    JOIN usuario_rol ur ON ur.id_usuario = u.id_usuario
                    JOIN rol_permiso rp ON rp.id_rol = ur.id_rol
                    JOIN permiso p ON p.id_permiso = rp.id_permiso
                    WHERE u.proveedor = 'POC' AND u.subject = :user AND u.estado = 'ACTIVO'
                      AND ur.fin IS NULL AND ur.revocado_en IS NULL AND rp.fin IS NULL
                      AND p.codigo = 'AUDITORIA_CONSULTAR' AND p.estado = 'ACTIVO'
                    """).param("user", username).query(Number.class).single();
            return asignados != null && asignados.longValue() > 0;
        } catch (DataAccessException ausente) {
            return false;
        }
    }

    /**
     * Propósito: devolver la pesquisa desde la bitácora vigente, sin las columnas que el modelo retiró.
     * Detalle: filtra actor, intervalo, acción y resultado traducido, y arma el evento con IP, agente y dispositivo vacíos.
     * Observación: un filtro de IP o dispositivo responde vacío porque esas columnas ya no existen. El usuario visible sale del actor cuando el directorio responde.
     */
    public List<Event> search(Filter filter) {
        String table = "auditoria_seguridad";
        StringBuilder sql = new StringBuilder("""
                SELECT id_evento, ocurrido_en, correlacion, actor, accion, id_recurso, resultado, decision_id, motivo,
                       ip_origen, agente, dispositivo_ref
                FROM %s WHERE 1=1
                """.formatted(table));
        Map<String, Object> parameters = new LinkedHashMap<>();
        addFilter(sql, parameters, "actor = :user", "user", databaseId(actorId(filter.user())));
        addFilter(sql, parameters, "ocurrido_en >= :from", "from", toOffset(filter.from()));
        addFilter(sql, parameters, "ocurrido_en < :until", "until", toOffset(filter.until()));
        addFilter(sql, parameters, "accion = :action", "action", filter.action());
        addFilter(sql, parameters, "ip_origen = :ip", "ip", safe(filter.ip(), 45));
        addFilter(sql, parameters, "dispositivo_ref = :device", "device", safe(filter.device(), 128));
        if (filter.outcome() != null) {
            addFilter(sql, parameters, "resultado = :outcome", "outcome", storedOutcome(Outcome.valueOf(filter.outcome())));
        }
        sql.append(" ORDER BY ocurrido_en DESC, id_evento DESC OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY");
        return storage.reader().sql(sql.toString()).params(parameters).param("limit", filter.limit()).param("offset", filter.offset())
                .query((row, index) -> {
                    UUID actor = readId(row, "actor");
                    UUID resource = readId(row, "id_recurso");
                    String motivo = row.getString("motivo");
                    return new Event(readId(row, "id_evento"),
                            row.getObject("ocurrido_en", OffsetDateTime.class).toInstant(), readId(row, "correlacion"),
                            subjectOf(actor), null, row.getString("accion"),
                            resource == null ? null : resource.toString(),
                            visibleOutcome(row.getString("resultado"), motivo), readId(row, "decision_id"),
                            policyOf(motivo), row.getString("ip_origen"), row.getString("agente"),
                            row.getString("dispositivo_ref"), null);
                })
                .list();
    }

    /**
     * Propósito: traducir el resultado de la aplicación al catálogo cerrado de la bitácora.
     * Detalle: denegado pasa a DENY, no disponible a ERROR y el resto a PERMIT.
     * Observación: NOT_APPLICABLE e INDETERMINATE no salen de este mapeo.
     */
    private static String storedOutcome(Outcome outcome) {
        return switch (outcome) {
            case DENIED -> "DENY";
            case UNAVAILABLE -> "ERROR";
            case RELEASE_AUTHORIZED, WRITE_AUTHORIZED, COMPLETED -> "PERMIT";
        };
    }

    /**
     * Propósito: conservar el resultado original y la política en el motivo, que sí admite texto corto.
     * Detalle: concatena el nombre del resultado y, si cabe, la versión de política.
     * Observación: recorta a 100 caracteres. No incluye RIT, IP ni agente.
     */
    private static String motivo(Outcome outcome, String policyVersion) {
        String value = policyVersion == null || policyVersion.isBlank() ? outcome.name() : outcome.name() + " " + policyVersion;
        return value.length() <= 100 ? value : value.substring(0, 100);
    }

    /**
     * Propósito: mostrar en la pesquisa el resultado que entendía la aplicación.
     * Detalle: si el motivo empieza por un nombre conocido, lo devuelve; si no, devuelve el valor almacenado.
     * Observación: no reconstruye IP ni dispositivo.
     */
    private static String visibleOutcome(String stored, String motivo) {
        if (motivo != null) {
            for (Outcome candidate : Outcome.values()) {
                if (motivo.equals(candidate.name()) || motivo.startsWith(candidate.name() + " ")) {
                    return candidate.name();
                }
            }
        }
        return stored;
    }

    /**
     * Propósito: recuperar la política guardada junto al resultado en el motivo.
     * Detalle: si hay un espacio después del resultado, devuelve el resto.
     * Observación: devuelve nulo cuando el motivo solo trae el resultado.
     */
    private static String policyOf(String motivo) {
        if (motivo == null) {
            return null;
        }
        int space = motivo.indexOf(' ');
        return space < 0 ? null : motivo.substring(space + 1);
    }

    private static String safe(String value, int max) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.replaceAll("[\\r\\n\\t]", " ").trim();
        return normalized.length() <= max ? normalized : normalized.substring(0, max);
    }

    /**
     * Propósito: identificar al actor sin copiar el nombre a la bitácora.
     * Detalle: busca el id del usuario activo en el directorio y, si no está, deriva un UUID del nombre.
     * Observación: el UUID derivado no es una clave del directorio.
     */
    private UUID actorId(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        try {
            return judicial.sql("""
                    SELECT id_usuario FROM usuario
                    WHERE proveedor = 'POC' AND subject = :user AND estado = 'ACTIVO'
                    """).param("user", username).query(String.class).optional()
                    .map(value -> {
                        try {
                            return UUID.fromString(value);
                        } catch (IllegalArgumentException rawOracleId) {
                            return UUID.nameUUIDFromBytes(username.getBytes());
                        }
                    }).orElse(UUID.nameUUIDFromBytes(username.getBytes()));
        } catch (DataAccessException ausente) {
            return UUID.nameUUIDFromBytes(username.getBytes());
        }
    }

    /**
     * Propósito: resolver el nombre visible del actor al consultar la bitácora.
     * Detalle: busca el subject del id en el directorio.
     * Observación: si el directorio no responde, el usuario del evento queda vacío.
     */
    private String subjectOf(UUID actor) {
        if (actor == null) {
            return null;
        }
        try {
            return judicial.sql("SELECT subject FROM usuario WHERE id_usuario = :id")
                    .param("id", actor.toString()).query(String.class).optional().orElse(null);
        } catch (DataAccessException ausente) {
            return null;
        }
    }

    /**
     * Propósito: aceptar solo un recurso que ya viene como UUID.
     * Detalle: parsea el texto y descarta RIT u otro identificador legible.
     * Observación: un RIT no entra en id_recurso.
     */
    private static UUID resourceId(String resource) {
        if (resource == null) {
            return null;
        }
        try {
            return UUID.fromString(resource);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /**
     * Propósito: fijar el hash propio del evento con los campos que no cambian.
     * Detalle: resume identificador, correlación, acción, resultado e instante.
     * Observación: el hash anterior queda nulo porque la cuenta de escritura no puede leer la cadena.
     */
    private static byte[] hash(UUID id, UUID correlation, String action, String outcome, Instant when) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(uuidBytes(id));
            digest.update(uuidBytes(correlation));
            digest.update(action.getBytes());
            digest.update(outcome.getBytes());
            digest.update(when.toString().getBytes());
            return digest.digest();
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("SHA-256 no está disponible.", missing);
        }
    }

    private Object databaseId(UUID value) {
        return value == null ? null : value.toString();
    }

    private static byte[] uuidBytes(UUID value) {
        ByteBuffer buffer = ByteBuffer.allocate(16);
        buffer.putLong(value.getMostSignificantBits());
        buffer.putLong(value.getLeastSignificantBits());
        return buffer.array();
    }

    /**
     * Propósito: leer un UUID tanto si el motor lo entrega como objeto o como 16 bytes.
     * Detalle: usa getObject y, si viene un arreglo de bytes, rearma el UUID.
     * Observación: un valor nulo sigue nulo. Otro tipo de columna provoca error de lectura.
     */
    private static UUID readId(ResultSet row, String column) throws SQLException {
        Object value = row.getObject(column);
        if (value == null) {
            return null;
        }
        if (value instanceof UUID uuid) {
            return uuid;
        }
        if (value instanceof byte[] bytes && bytes.length == 16) {
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            return new UUID(buffer.getLong(), buffer.getLong());
        }
        return UUID.fromString(value.toString());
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

    public enum Action {
        RESERVED_CONTENT_ACCESS, RESERVED_CONTENT_WRITE, AUDIT_QUERY_EXECUTED,
        SESSION_LOGIN_SUCCEEDED, SESSION_LOGIN_FAILED, SESSION_LOGOUT,
        GRANT_CREATED, GRANT_REVOKED, EXCEPTIONAL_ACCESS_GRANTED, SIMULATION_ACCESS,
        PUBLIC_CASE_CREATED, RESERVED_CASE_CREATED,
        MODEL_CAUSA_CONSULTADA, MODEL_CAUSA_LISTADA, MODEL_CAUSA_CREADA, MODEL_CAUSA_MODIFICADA,
        MODEL_DOCUMENTO_CREADO, MODEL_DOCUMENTO_LISTADO, MODEL_DOCUMENTO_MODIFICADO,
        MODEL_RESERVA_CREADA, MODEL_RESERVA_LEVANTADA,
        MODEL_USUARIO_CREADO, MODEL_USUARIO_CERRADO, MODEL_ROL_ASIGNADO, MODEL_ROL_CERRADO,
        MODEL_ROL_CREADO, MODEL_PERMISO_ASIGNADO, MODEL_POLITICA_MODIFICADA,
        MODEL_REGLAS_CONSULTADAS, MODEL_SESION_REVOCADA, ACCESS_DENIED
    }

    public enum Outcome { RELEASE_AUTHORIZED, WRITE_AUTHORIZED, COMPLETED, DENIED, UNAVAILABLE }

    public record Filter(String user, Instant from, Instant until, String ip, String device, String action, String outcome,
            int offset, int limit) {}

    public record Event(UUID id, Instant ocurridoEn, UUID solicitudId, String usuario, UUID sesionRef, String accion,
            String recurso, String resultado, UUID decisionId, String politica, String ip, String agente, String dispositivoRef,
            UUID delegacionId) {}
}
