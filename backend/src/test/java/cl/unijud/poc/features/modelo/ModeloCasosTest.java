package cl.unijud.poc.features.modelo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import cl.unijud.poc.shareds.security.SyntheticTotp;
import cl.unijud.poc.shareds.cryptography.ReservadoOperativo;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"server.ssl.enabled=false", "poc.login.max-attempts=30", "poc.crypto.seed-fixtures=false",
                "poc.crypto.rotate-keys=false", "poc.crypto.ephemeral-kek=false",
                "poc.login.sync-startup-credentials=true",
                "spring.profiles.active=oracle", "spring.flyway.enabled=false",
                "spring.datasource.url=jdbc:oracle:thin:@//127.0.0.1:1521/UNIJUDPDB",
                "spring.datasource.username=UNIJUD_APP",
                "POC_AUDIT_JDBC_URL=jdbc:oracle:thin:@//127.0.0.1:1521/UNIJUDPDB"})
@Import(ModeloCasosTest.TimeConfiguration.class)
class ModeloCasosTest {
    private static final String PASSWORD = UUID.randomUUID().toString();
    private static final String CIVIL_PASSWORD = UUID.randomUUID().toString();
    private static final String LABOR_PASSWORD = UUID.randomUUID().toString();
    private static final String AUDITOR_PASSWORD = UUID.randomUUID().toString();
    private static final String ADMIN_PASSWORD = UUID.randomUUID().toString();
    private static final String SUPPORT_PASSWORD = UUID.randomUUID().toString();
    private static final String SEGURIDAD_PASSWORD = UUID.randomUUID().toString();
    private static final String TRIBUNAL_PASSWORD = UUID.randomUUID().toString();
    private static final String INGRESADOR_PASSWORD = UUID.randomUUID().toString();
    private static final String TRAMITADOR_PASSWORD = UUID.randomUUID().toString();
    /** Usa la KEK sintética persistente del Oracle aislado; nunca genera otra para leer el corpus existente. */
    private static final AtomicReference<String> KEK = new AtomicReference<>(secreto("crypto/POC_KEK_V1"));
    private static final String CARATULA = "CARATULA-SECRETA-MODELO";
    private static final String CONTENIDO = fixture("fixtures/comprobante-transaccion-sintetico.txt");
    private static final String CONTENIDO_TEXTO_API = CONTENIDO.replaceAll("\\R", " ");
    private static final int LOTE = 100000 + (int) (System.currentTimeMillis() % 800000);
    private static final String CERRADO = "TO_TIMESTAMP_TZ('2026-05-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM')";

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ReservadoOperativo reservado;

    @Autowired
    PasswordEncoder claves;

    private static JdbcClient jdbcCierre;
    private static PasswordEncoder clavesCierre;

    @Autowired
    AtomicReference<Instant> fixtureNow;

    private final SyntheticTotp totp = new SyntheticTotp();

    @DynamicPropertySource
    static void cuentas(DynamicPropertyRegistry registry) {
        String oracleHost = System.getenv().getOrDefault("POC_TEST_ORACLE_HOST", "127.0.0.1");
        String oracleUrl = "jdbc:oracle:thin:@//" + oracleHost + ":1521/UNIJUDPDB";
        registry.add("spring.datasource.url", () -> oracleUrl);
        registry.add("POC_AUDIT_JDBC_URL", () -> oracleUrl);
        registry.add("POC_LOGIN_PASSWORD", () -> PASSWORD);
        registry.add("POC_RESERVED_CIVIL_PASSWORD", () -> CIVIL_PASSWORD);
        registry.add("POC_RESERVED_LABOR_PASSWORD", () -> LABOR_PASSWORD);
        registry.add("POC_AUDITOR_PASSWORD", () -> AUDITOR_PASSWORD);
        registry.add("POC_ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
        registry.add("POC_SOPORTE_PASSWORD", () -> SUPPORT_PASSWORD);
        registry.add("POC_SEGURIDAD_PASSWORD", () -> SEGURIDAD_PASSWORD);
        registry.add("POC_TRIBUNAL_PASSWORD", () -> TRIBUNAL_PASSWORD);
        registry.add("POC_INGRESADOR_PASSWORD", () -> INGRESADOR_PASSWORD);
        registry.add("POC_TRAMITADOR_PASSWORD", () -> TRAMITADOR_PASSWORD);
        registry.add("POC_LOGIN_TOTP_SECRET", () -> SyntheticTotp.LOGIN);
        registry.add("POC_RESERVED_CIVIL_TOTP_SECRET", () -> SyntheticTotp.CIVIL);
        registry.add("POC_RESERVED_LABOR_TOTP_SECRET", () -> SyntheticTotp.LABOR);
        registry.add("POC_AUDITOR_TOTP_SECRET", () -> SyntheticTotp.AUDITOR);
        registry.add("POC_ADMIN_TOTP_SECRET", () -> SyntheticTotp.ADMIN);
        registry.add("POC_SOPORTE_TOTP_SECRET", () -> SyntheticTotp.SUPPORT);
        registry.add("POC_SEGURIDAD_TOTP_SECRET", () -> SyntheticTotp.SEGURIDAD);
        registry.add("POC_TRIBUNAL_TOTP_SECRET", () -> SyntheticTotp.TRIBUNAL);
        registry.add("POC_INGRESADOR_TOTP_SECRET", () -> SyntheticTotp.INGRESADOR);
        registry.add("POC_TRAMITADOR_TOTP_SECRET", () -> SyntheticTotp.TRAMITADOR);
        registry.add("POC_ACTIVE_KEK_VERSION", () -> "V1");
        registry.add("POC_KEK_V1", KEK::get);
        registry.add("SPRING_DATASOURCE_PASSWORD", () -> secreto("bd/ORACLE_JUDICIAL_PASSWORD"));
        registry.add("spring.datasource.password", () -> secreto("bd/ORACLE_JUDICIAL_PASSWORD"));
        registry.add("POC_AUDIT_DB_WRITER_PASSWORD", () -> secreto("bd/POC_AUDIT_DB_WRITER_PASSWORD"));
        registry.add("POC_AUDIT_DB_READER_PASSWORD", () -> secreto("bd/POC_AUDIT_DB_READER_PASSWORD"));
    }

    /**
     * Propósito: confirmar que el laboratorio Oracle ya tiene las cuentas del modelo.
     * Detalle: exige al menos las nueve cuentas POC y deja los dos borradores de política si faltan.
     * Observación: no crea roles ni permisos. El catálogo lo sembró el DDL.
     */
    @BeforeEach
    void preparar() {
        jdbcCierre = jdbc;
        clavesCierre = claves;
        assertThat(jdbc.sql("SELECT COUNT(*) FROM usuario WHERE proveedor = 'POC' AND estado = 'ACTIVO'")
                .query(Number.class).single().longValue()).isGreaterThanOrEqualTo(9);
        jdbc.sql("""
                UPDATE usuario_rol
                   SET fin = inicio + INTERVAL '1' SECOND, revocado_en = inicio + INTERVAL '1' SECOND
                WHERE fin IS NULL
                  AND id_usuario = (SELECT id_usuario FROM usuario WHERE subject = 'ingresador-demo')
                  AND id_rol = (SELECT id_rol FROM rol WHERE codigo = 'JUEZ')
                """).update();
        jdbc.sql("""
                UPDATE rol_permiso SET fin = inicio + INTERVAL '1' SECOND
                WHERE fin IS NULL
                  AND id_rol = (SELECT id_rol FROM rol WHERE codigo = 'AUDITOR')
                  AND id_permiso = (SELECT id_permiso FROM permiso WHERE codigo = 'CAUSA_LISTAR')
                """).update();
        asegurarPoliticas();
        jdbc.sql("""
                MERGE INTO clasificacion_seguridad destino
                USING (SELECT '00000000-0000-0000-0000-0000000000f5' AS id_clasificacion,
                              'PUBLICA' AS codigo, 'Causa de acceso publico' AS descripcion FROM dual) origen
                   ON (destino.codigo = origen.codigo)
                 WHEN NOT MATCHED THEN INSERT (id_clasificacion, codigo, descripcion)
                 VALUES (origen.id_clasificacion, origen.codigo, origen.descripcion)
                """).update();
    }

    /**
     * Propósito: dejar una política en borrador y otra publicada para el caso de modificación.
     * Detalle: inserta cada código solo si no existe, firmado por la semilla del catálogo.
     * Observación: no reescribe una versión publicada.
     */
    private void asegurarPoliticas() {
        String autor = jdbc.sql("SELECT id_usuario FROM usuario WHERE subject = 'semilla-modelo'")
                .query(String.class).single();
        byte[] hash = new byte[32];
        politica("POLITICA_BORRADOR", "Texto inicial", "BORRADOR", fijo(220), fijo(221), autor, hash);
        politica("POLITICA_PUBLICADA", "Texto cerrado", "PUBLICADA", fijo(222), fijo(223), autor, hash);
    }

    private void politica(String codigo, String proposito, String estado, String politica, String version,
            String autor, byte[] hash) {
        Integer ya = jdbc.sql("SELECT COUNT(*) FROM politica_reserva WHERE codigo = :codigo")
                .param("codigo", codigo).query(Integer.class).single();
        if (ya != null && ya > 0) {
            return;
        }
        jdbc.sql("INSERT INTO politica_reserva (id_politica, codigo, proposito) VALUES (:id, :codigo, :proposito)")
                .param("id", politica).param("codigo", codigo).param("proposito", proposito).update();
        jdbc.sql("""
                INSERT INTO politica_reserva_version (
                    id_politica_version, id_politica, num_version, estado, hash_contenido, id_autor)
                VALUES (:id, :politica, 1, :estado, :hash, :autor)
                """).param("id", version).param("politica", politica).param("estado", estado)
                .param("hash", hash).param("autor", autor).update();
    }

    /**
     * Propósito: devolver a las diez cuentas de arranque la clave del laboratorio.
     * Detalle: lee cada secreto de sistema, calcula el hash y lo escribe con su semilla.
     * Observación: no imprime las claves. Si falta un archivo, corta y no sigue con las cuentas restantes.
     */
    @AfterAll
    static void devolverCredencialesDeArranque() {
        if (jdbcCierre == null || clavesCierre == null) {
            return;
        }
        devolver("consulta-demo", "POC_LOGIN_PASSWORD", "POC_LOGIN_TOTP_SECRET");
        devolver("lector-civil", "POC_RESERVED_CIVIL_PASSWORD", "POC_RESERVED_CIVIL_TOTP_SECRET");
        devolver("lector-laboral", "POC_RESERVED_LABOR_PASSWORD", "POC_RESERVED_LABOR_TOTP_SECRET");
        devolver("auditor-demo", "POC_AUDITOR_PASSWORD", "POC_AUDITOR_TOTP_SECRET");
        devolver("admin-demo", "POC_ADMIN_PASSWORD", "POC_ADMIN_TOTP_SECRET");
        devolver("soporte-demo", "POC_SOPORTE_PASSWORD", "POC_SOPORTE_TOTP_SECRET");
        devolver("seguridad-demo", "POC_SEGURIDAD_PASSWORD", "POC_SEGURIDAD_TOTP_SECRET");
        devolver("tribunal-demo", "POC_TRIBUNAL_PASSWORD", "POC_TRIBUNAL_TOTP_SECRET");
        devolver("ingresador-demo", "POC_INGRESADOR_PASSWORD", "POC_INGRESADOR_TOTP_SECRET");
        devolver("tramitador-demo", "POC_TRAMITADOR_PASSWORD", "POC_TRAMITADOR_TOTP_SECRET");
    }

    /**
     * Propósito: reponer la credencial de una cuenta demo después de la prueba.
     * Detalle: codifica la clave del archivo y actualiza la fila activa junto con la semilla.
     * Observación: no abre una cuenta cerrada.
     */
    private static void devolver(String usuario, String clave, String semilla) {
        jdbcCierre.sql("""
                UPDATE usuario
                   SET clave_hash = :hash, semilla_totp = :semilla
                 WHERE proveedor = 'POC' AND subject = :usuario AND estado = 'ACTIVO'
                """).param("hash", clavesCierre.encode(secreto("sistema/" + clave)))
                .param("semilla", secreto("sistema/" + semilla))
                .param("usuario", usuario).update();
    }

    private static String secreto(String relativo) {
        try {
            return Files.readString(Path.of("..", ".poc", "docker-secrets", relativo)).trim();
        } catch (IOException fallo) {
            throw new IllegalStateException("Falta el secreto de laboratorio " + relativo);
        }
    }

    private static String fixture(String relativo) {
        try (var stream = ModeloCasosTest.class.getClassLoader().getResourceAsStream(relativo)) {
            if (stream == null) throw new IllegalStateException("Fixture no encontrado: " + relativo);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo leer fixture: " + relativo, ex);
        }
    }

    private static String rit(int salto) {
        return "C-" + (LOTE + salto) + "-2026";
    }

    @Test
    void puenteYConsultaDelModelo() throws Exception {
        String rit = rit(10);
        assertEmpty(get("/api/v1/modelo/permisos", null), 401);
        var permisos = json(get("/api/v1/modelo/permisos", entrar("consulta-demo", PASSWORD)));
        assertThat(permisos.getString("usuario")).isEqualTo("consulta-demo");
        assertThat(permisos.getJSONArray("permisos").toString()).contains("CAUSA_LISTAR").doesNotContain("CAUSA_CREAR");
        assertEmpty(jsonPost("/api/v1/modelo/causas", "{\"rit\":\"" + rit + "\",\"caratula\":\"" + CARATULA + "\"}",
                entrar("consulta-demo", PASSWORD)), 403);
        String creada = entrar("ingresador-demo", INGRESADOR_PASSWORD);
        var alta = json(jsonPost("/api/v1/modelo/causas",
                "{\"rit\":\"" + rit + "\",\"caratula\":\"" + CARATULA + "\",\"tribunal\":\"LABORAL-01\"}", creada));
        assertThat(alta.getString("tribunal")).isEqualTo("CIVIL-01");
        assertThat(alta.getString("clasificacion")).isEqualTo("RESTRINGIDO");
        assertThat(alta.toString()).doesNotContain(CARATULA);
        byte[] caratula = jdbc.sql("""
                SELECT caratula_cifrada FROM causa_version
                ORDER BY registrado_en DESC
                FETCH FIRST 1 ROW ONLY
                """).query(byte[].class).single();
        assertThat(new String(caratula, StandardCharsets.UTF_8)).doesNotContain(CARATULA);
        var consulta = json(jsonGet("/api/v1/modelo/causas?rit=" + rit, entrar("consulta-demo", PASSWORD)));
        assertThat(consulta.getString("rit")).isEqualTo(rit);
        assertThat(consulta.getString("estado")).isEqualTo("INGRESADA");
        assertThat(consulta.toString()).doesNotContain(CARATULA);
        assertEmpty(jsonGet("/api/v1/modelo/causas?rit=C-999-2026", entrar("consulta-demo", PASSWORD)), 404);
        assertEmpty(jsonGet("/api/v1/modelo/causas?rit=no-es-rit", entrar("consulta-demo", PASSWORD)), 400);
        assertEmpty(jsonGet("/api/v1/modelo/causas?rit=" + rit, entrar("ingresador-demo", INGRESADOR_PASSWORD)), 403);
        assertEmpty(jsonGet("/api/v1/modelo/causas?rit=" + rit, entrar("auditor-demo", AUDITOR_PASSWORD)), 403);
    }

    @Test
    void altaPermiteElegirPublicaOReservadaYElServidorConservaLaClasificacion() throws Exception {
        String publica = rit(90);
        var altaPublica = json(jsonPost("/api/v1/modelo/causas",
                "{\"rit\":\"" + publica + "\",\"caratula\":\"PUBLICA E2E\",\"clasificacion\":\"PUBLICA\"}",
                entrar("ingresador-demo", INGRESADOR_PASSWORD)));
        assertThat(altaPublica.getString("clasificacion")).isEqualTo("PUBLICA");
        var consultaPublica = json(jsonGet("/api/v1/modelo/causas?rit=" + publica,
                entrar("consulta-demo", PASSWORD)));
        assertThat(consultaPublica.getString("clasificacion")).isEqualTo("PUBLICA");

        String reservada = rit(91);
        var altaReservada = json(jsonPost("/api/v1/modelo/causas",
                "{\"rit\":\"" + reservada + "\",\"caratula\":\"RESERVADA E2E\",\"clasificacion\":\"RESERVADO\"}",
                entrar("ingresador-demo", INGRESADOR_PASSWORD)));
        assertThat(altaReservada.getString("clasificacion")).isEqualTo("RESERVADO");
        assertThat(json(jsonGet("/api/v1/modelo/causas?rit=" + reservada,
                entrar("consulta-demo", PASSWORD))).getString("clasificacion")).isEqualTo("RESERVADO");
        assertEmpty(jsonGet("/api/v1/modelo/causas?rit=" + reservada,
                entrar("lector-laboral", LABOR_PASSWORD)), 403);
    }

    @Test
    void accesoPorTribunalYModificacion() throws Exception {
        String rit = rit(11);
        crear(rit);
        assertEmpty(jsonGet("/api/v1/modelo/causas?rit=" + rit, entrar("lector-laboral", LABOR_PASSWORD)), 403);
        var juez = json(jsonGet("/api/v1/modelo/causas?rit=" + rit, entrar("lector-civil", CIVIL_PASSWORD)));
        assertThat(juez.getString("tribunal")).isEqualTo("CIVIL-01");
        assertEmpty(jsonPost("/api/v1/modelo/causas/modificacion", "{\"rit\":\"" + rit + "\",\"estado\":\"EN_TRAMITE\"}",
                entrar("consulta-demo", PASSWORD)), 403);
        assertEmpty(jsonPost("/api/v1/modelo/causas/modificacion", "{\"rit\":\"" + rit + "\",\"estado\":\"EN_TRAMITE\"}",
                entrar("ingresador-demo", INGRESADOR_PASSWORD)), 403);
        var modificado = json(jsonPost("/api/v1/modelo/causas/modificacion",
                "{\"rit\":\"" + rit + "\",\"estado\":\"EN_TRAMITE\"}", entrar("tramitador-demo", TRAMITADOR_PASSWORD)));
        assertThat(modificado.getString("estado")).isEqualTo("EN_TRAMITE");
    }

    @Test
    void rolCerradoNiegaLaSiguienteLlamadaYElLogoutInvalida() throws Exception {
        String rit = rit(12);
        crear(rit);
        try {
            jdbc.sql("""
                    UPDATE usuario_rol SET fin = %s, revocado_en = %s
                    WHERE id_usuario = (SELECT id_usuario FROM usuario WHERE subject = 'tramitador-demo')
                      AND id_rol = (SELECT id_rol FROM rol WHERE codigo = 'TRAMITADOR')
                    """.formatted(CERRADO, CERRADO)).update();
            assertEmpty(jsonPost("/api/v1/modelo/causas/modificacion", "{\"rit\":\"" + rit + "\",\"estado\":\"TERMINADA\"}",
                    entrar("tramitador-demo", TRAMITADOR_PASSWORD)), 403);
        } finally {
            jdbc.sql("""
                    UPDATE usuario_rol SET fin = NULL, revocado_en = NULL
                    WHERE id_usuario = (SELECT id_usuario FROM usuario WHERE subject = 'tramitador-demo')
                      AND id_rol = (SELECT id_rol FROM rol WHERE codigo = 'TRAMITADOR')
                    """).update();
        }
        String sesion = entrar("consulta-demo", PASSWORD);
        assertEmpty(jsonPost("/api/v1/sesion/logout", "", sesion), 204);
        assertEmpty(get("/api/v1/modelo/permisos", sesion), 401);
    }

    @Test
    void documentoCifradoYSuModificacion() throws Exception {
        String rit = rit(13);
        crear(rit);
        var alta = json(jsonPost("/api/v1/modelo/documentos",
                new JSONObject().put("rit", rit).put("nombre", "oficio").put("contenido", CONTENIDO_TEXTO_API).toString(),
                entrar("ingresador-demo", INGRESADOR_PASSWORD)));
        String id = alta.getString("id");
        var lista = new JSONArray(jsonGet("/api/v1/modelo/documentos?rit=" + rit,
                entrar("consulta-demo", PASSWORD)).body());
        assertThat(lista.toString()).doesNotContain(CONTENIDO);
        assertEmpty(jsonGet("/api/v1/modelo/documentos/" + id + "/contenido", entrar("consulta-demo", PASSWORD)), 403);
        assertEmpty(jsonGet("/api/v1/modelo/documentos/" + id + "/contenido", entrar("ingresador-demo", INGRESADOR_PASSWORD)), 403);
        var descarga = json(jsonGet("/api/v1/modelo/documentos/" + id + "/contenido", entrar("lector-civil", CIVIL_PASSWORD)));
        assertThat(descarga.getString("contenido")).isEqualTo(CONTENIDO_TEXTO_API);
        byte[] guardado = jdbc.sql("""
                SELECT dv.contenido FROM documento d
                JOIN documento_version dv ON dv.id_documento_version = d.id_version_vigente
                WHERE d.id_documento = :id
                """).param("id", id).query(byte[].class).single();
        assertThat(new String(guardado, StandardCharsets.UTF_8)).doesNotContain(CONTENIDO);
        assertEmpty(jsonPost("/api/v1/modelo/documentos/" + id + "/modificacion",
                "{\"contenido\":\"OTRO-TEXTO-RESERVADO\"}", entrar("consulta-demo", PASSWORD)), 403);
        var cambio = jsonPost("/api/v1/modelo/documentos/" + id + "/modificacion",
                "{\"contenido\":\"OTRO-TEXTO-RESERVADO\"}", entrar("tramitador-demo", TRAMITADOR_PASSWORD));
        assertThat(cambio.statusCode()).isEqualTo(200);
        assertThat(cambio.body()).doesNotContain("OTRO-TEXTO-RESERVADO");
        var segunda = json(jsonGet("/api/v1/modelo/documentos/" + id + "/contenido", entrar("tramitador-demo", TRAMITADOR_PASSWORD)));
        assertThat(segunda.getString("contenido")).isEqualTo("OTRO-TEXTO-RESERVADO");
    }

    @Test
    void reservaAutorizacionYSimulacion() throws Exception {
        String rit = rit(14);
        crear(rit);
        assertEmpty(jsonPost("/api/v1/modelo/reservas", "{\"rit\":\"" + rit + "\"}", entrar("ingresador-demo", INGRESADOR_PASSWORD)), 403);
        var reservada = json(jsonPost("/api/v1/modelo/reservas", "{\"rit\":\"" + rit + "\"}", entrar("tribunal-demo", TRIBUNAL_PASSWORD)));
        assertThat(reservada.getString("clasificacion")).isEqualTo("RESERVADO");
        var levantada = json(jsonPost("/api/v1/modelo/reservas/levantamiento", "{\"rit\":\"" + rit + "\"}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)));
        assertThat(levantada.getString("clasificacion")).isEqualTo("RESTRINGIDO");
        assertEmpty(jsonPost("/api/v1/modelo/reservas/levantamiento", "{\"rit\":\"" + rit + "\"}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)), 409);
        assertEmpty(jsonGet("/api/v1/modelo/causas?rit=" + rit + "", entrar("lector-laboral", LABOR_PASSWORD)), 403);
        assertEmpty(jsonPost("/api/v1/modelo/autorizaciones",
                "{\"rit\":\"" + rit + "\",\"beneficiario\":\"seguridad-demo\",\"minutos\":30,\"motivo\":\"propio\"}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)), 403);
        assertEmpty(jsonPost("/api/v1/modelo/autorizaciones",
                "{\"rit\":\"" + rit + "\",\"beneficiario\":\"lector-laboral\",\"minutos\":30,\"motivo\":\"cobertura\"}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)), 204);
        var simulada = json(jsonGet("/api/v1/modelo/simulacion?rit=" + rit + "&beneficiario=lector-laboral",
                entrar("tribunal-demo", TRIBUNAL_PASSWORD)));
        assertThat(simulada.getString("efecto")).isEqualTo("ALLOW");
        assertEmpty(jsonGet("/api/v1/modelo/simulacion?rit=" + rit + "&beneficiario=lector-laboral",
                entrar("lector-civil", CIVIL_PASSWORD)), 403);
        var vista = json(jsonGet("/api/v1/modelo/causas?rit=" + rit + "", entrar("lector-laboral", LABOR_PASSWORD)));
        assertThat(vista.getString("rit")).isEqualTo("" + rit + "");
        assertEmpty(jsonPost("/api/v1/modelo/autorizaciones/revocacion",
                "{\"rit\":\"" + rit + "\",\"beneficiario\":\"lector-laboral\"}", entrar("tribunal-demo", TRIBUNAL_PASSWORD)), 204);
        assertEmpty(jsonGet("/api/v1/modelo/causas?rit=" + rit + "", entrar("lector-laboral", LABOR_PASSWORD)), 403);
        var reglas = new JSONArray(jsonGet("/api/v1/modelo/reglas?rit=" + rit + "", entrar("lector-civil", CIVIL_PASSWORD)).body());
        assertThat(reglas.toString()).contains("lector-laboral").doesNotContain("cobertura");
        assertEmpty(jsonGet("/api/v1/modelo/reglas?rit=" + rit + "", entrar("ingresador-demo", INGRESADOR_PASSWORD)), 403);
        String causaId = causaIdPorRit(rit);
        String recursoId = jdbc.sql("""
                SELECT id_recurso FROM recurso_protegido
                WHERE id_causa = :causa AND codigo_tipo = 'CAUSA' AND ROWNUM = 1
                """).param("causa", causaId).query(String.class).single();
        String lectorId = jdbc.sql("SELECT id_usuario FROM usuario WHERE subject = 'lector-civil' AND ROWNUM = 1")
                .query(String.class).single();
        String ambitoId = jdbc.sql("SELECT id_ambito FROM ambito WHERE tipo = 'GLOBAL' AND fin IS NULL AND ROWNUM = 1")
                .query(String.class).single();
        String claveId = jdbc.sql("SELECT id_clave FROM clave_referencia WHERE codigo = 'unijud-politica-enc' AND ROWNUM = 1")
                .query(String.class).single();
        int denegaciones = jdbc.sql("""
                INSERT INTO regla_acceso (
                    id_regla, id_recurso, id_causa, tipo_destinatario, id_usuario, id_ambito, efecto, heredable,
                    inicio, otorgante, id_clave)
                VALUES (
                    :id, :recurso, :causa, 'USUARIO', :usuario, :ambito, 'DENY', 0,
                    TO_TIMESTAMP_TZ('2026-01-01 00:00:00 +00:00', 'YYYY-MM-DD HH24:MI:SS TZH:TZM'),
                    :usuario, :clave)
                """).param("id", fijo(900)).param("recurso", recursoId).param("causa", causaId)
                .param("usuario", lectorId).param("ambito", ambitoId).param("clave", claveId).update();
        assertThat(denegaciones).isEqualTo(1);
        try {
            var denegada = json(jsonGet("/api/v1/modelo/simulacion?rit=" + rit + "&beneficiario=lector-civil",
                    entrar("seguridad-demo", SEGURIDAD_PASSWORD)));
            assertThat(denegada.getString("efecto")).isEqualTo("DENY");
            assertEmpty(jsonGet("/api/v1/modelo/causas?rit=" + rit + "", entrar("lector-civil", CIVIL_PASSWORD)), 403);
        } finally {
            jdbc.sql("DELETE FROM regla_acceso WHERE id_regla = :id").param("id", fijo(900)).update();
        }
    }

    @Test
    void asignarRolPermisoYModificarAsignacionYBorrador() throws Exception {
        assertEmpty(jsonPost("/api/v1/modelo/roles", "{\"usuario\":\"admin-demo\",\"rol\":\"JUEZ\"}",
                entrar("admin-demo", ADMIN_PASSWORD)), 403);
        assertEmpty(jsonPost("/api/v1/modelo/roles", "{\"usuario\":\"ingresador-demo\",\"rol\":\"JUEZ\"}",
                entrar("consulta-demo", PASSWORD)), 403);
        assertEmpty(jsonPost("/api/v1/modelo/roles", "{\"usuario\":\"ingresador-demo\",\"rol\":\"JUEZ\"}",
                entrar("admin-demo", ADMIN_PASSWORD)), 204);
        assertThat(jsonGet("/api/v1/modelo/causas", entrar("ingresador-demo", INGRESADOR_PASSWORD)).statusCode()).isEqualTo(200);
        assertEmpty(jsonPost("/api/v1/modelo/roles/cierre", "{\"usuario\":\"admin-demo\",\"rol\":\"ADMINISTRADOR_SISTEMA\"}",
                entrar("admin-demo", ADMIN_PASSWORD)), 403);
        assertEmpty(jsonPost("/api/v1/modelo/roles/cierre", "{\"usuario\":\"ingresador-demo\",\"rol\":\"JUEZ\"}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)), 204);
        assertEmpty(jsonGet("/api/v1/modelo/causas", entrar("ingresador-demo", INGRESADOR_PASSWORD)), 403);
        assertEmpty(jsonPost("/api/v1/modelo/permisos", "{\"rol\":\"AUDITOR\",\"permiso\":\"CAUSA_LISTAR\"}",
                entrar("admin-demo", ADMIN_PASSWORD)), 403);
        assertEmpty(jsonPost("/api/v1/modelo/permisos", "{\"rol\":\"AUDITOR\",\"permiso\":\"DOCUMENTO_EXPORTAR\"}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)), 409);
        assertEmpty(jsonPost("/api/v1/modelo/permisos", "{\"rol\":\"AUDITOR\",\"permiso\":\"CAUSA_LISTAR\"}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)), 204);
        assertThat(json(jsonGet("/api/v1/modelo/permisos", entrar("auditor-demo", AUDITOR_PASSWORD)))
                .getJSONArray("permisos").toString()).contains("CAUSA_LISTAR");
        jdbc.sql("""
                UPDATE rol_permiso SET fin = inicio + INTERVAL '1' SECOND
                WHERE id_permiso = (SELECT id_permiso FROM permiso WHERE codigo = 'CAUSA_LISTAR')
                  AND id_rol = (SELECT id_rol FROM rol WHERE codigo = 'AUDITOR')
                  AND fin IS NULL
                """).update();
        var borrador = json(jsonPost("/api/v1/modelo/politicas/borrador",
                "{\"codigo\":\"POLITICA_BORRADOR\",\"proposito\":\"Texto ajustado\"}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)));
        assertThat(borrador.getString("proposito")).isEqualTo("Texto ajustado");
        assertEmpty(jsonPost("/api/v1/modelo/politicas/borrador",
                "{\"codigo\":\"POLITICA_PUBLICADA\",\"proposito\":\"No debe cambiar\"}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)), 409);
        assertEmpty(jsonPost("/api/v1/modelo/politicas/borrador",
                "{\"codigo\":\"POLITICA_BORRADOR\",\"proposito\":\"Otro\"}", entrar("admin-demo", ADMIN_PASSWORD)), 403);
    }

    /**
     * Propósito: comprobar el alta histórica pública y reservada sobre Oracle.
     * Detalle: exige 201 con el tribunal del servidor, niega el rol cruzado y el campo extra, responde 409 si el RIT existe y oculta la reservada en la consulta pública.
     * Observación: escribe en las tablas históricas por sinónimo. No reemplaza el alta del modelo.
     */
    /**
     * Propósito: comprobar el alta y la baja de una cuenta que no entra por secreto.
     * Detalle: niega a seguridad y a la propia cuenta, crea el subject, impide repetirlo activo, lo cierra y lo vuelve a abrir.
     * Observación: no escribe clave ni TOTP. Reabrir no devuelve los roles que cerró la baja.
     */
    /**
     * Propósito: comprobar que un rol nuevo nace con los permisos marcados.
     * Detalle: niega al administrador de sistema, crea el rol y rechaza el código repetido y DOCUMENTO_EXPORTAR.
     * Observación: no asigna el rol a una cuenta.
     */
    @Test
    void crearRolConPermisosMarcados() throws Exception {
        String codigo = "S" + LOTE;
        assertEmpty(jsonPost("/api/v1/modelo/roles/definicion",
                "{\"codigo\":\"" + codigo + "\",\"nombre\":\"Secretaria A\",\"permisos\":[\"CAUSA_LISTAR\"]}",
                entrar("admin-demo", ADMIN_PASSWORD)), 403);
        var creado = json(jsonPost("/api/v1/modelo/roles/definicion",
                "{\"codigo\":\"" + codigo + "\",\"nombre\":\"Secretaria A\",\"permisos\":[\"CAUSA_LISTAR\"]}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)));
        assertThat(creado.getString("codigo")).isEqualTo(codigo);
        assertThat(creado.getJSONArray("permisos").toString()).contains("CAUSA_LISTAR");
        assertEmpty(jsonPost("/api/v1/modelo/roles/definicion",
                "{\"codigo\":\"" + codigo + "\",\"nombre\":\"Otra\",\"permisos\":[\"CAUSA_LISTAR\"]}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)), 409);
        assertEmpty(jsonPost("/api/v1/modelo/roles/definicion",
                "{\"codigo\":\"S" + (LOTE + 1) + "\",\"nombre\":\"Exporta\",\"permisos\":[\"DOCUMENTO_EXPORTAR\"]}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)), 409);
    }

    @Test
    void altaYBajaDeUsuario() throws Exception {
        String cuenta = "cuenta-" + LOTE;
        assertEmpty(jsonPost("/api/v1/modelo/usuarios", "{\"usuario\":\"" + cuenta + "\"}",
                entrar("seguridad-demo", SEGURIDAD_PASSWORD)), 403);
        assertEmpty(jsonPost("/api/v1/modelo/usuarios", "{\"usuario\":\"admin-demo\"}",
                entrar("admin-demo", ADMIN_PASSWORD)), 409);
        assertEmpty(jsonPost("/api/v1/modelo/usuarios/baja", "{\"usuario\":\"admin-demo\"}",
                entrar("admin-demo", ADMIN_PASSWORD)), 403);
        var alta = json(jsonPost("/api/v1/modelo/usuarios", "{\"usuario\":\"" + cuenta + "\"}",
                entrar("admin-demo", ADMIN_PASSWORD)));
        assertThat(alta.getString("usuario")).isEqualTo(cuenta);
        assertThat(alta.getString("estado")).isEqualTo("ACTIVO");
        assertEmpty(jsonPost("/api/v1/modelo/usuarios", "{\"usuario\":\"" + cuenta + "\"}",
                entrar("admin-demo", ADMIN_PASSWORD)), 409);
        assertEmpty(jsonPost("/api/v1/modelo/usuarios/baja", "{\"usuario\":\"" + cuenta + "\"}",
                entrar("admin-demo", ADMIN_PASSWORD)), 204);
        var reabierta = json(jsonPost("/api/v1/modelo/usuarios", "{\"usuario\":\"" + cuenta + "\"}",
                entrar("admin-demo", ADMIN_PASSWORD)));
        assertThat(reabierta.getString("estado")).isEqualTo("ACTIVO");
        assertEmpty(jsonPost("/api/v1/modelo/usuarios/baja", "{\"usuario\":\"" + cuenta + "\"}",
                entrar("admin-demo", ADMIN_PASSWORD)), 204);
        assertEmpty(jsonPost("/api/v1/modelo/usuarios/baja", "{\"usuario\":\"" + cuenta + "\"}",
                entrar("admin-demo", ADMIN_PASSWORD)), 404);
    }

    /**
     * Propósito: negar una mutación que no trae el token CSRF de la sesión.
     * Detalle: el login, el logout y el alta pública sin token responden 403 y la sesión autenticada sigue vigente.
     * Observación: no recorre todas las mutaciones del modelo. El alta usa la ruta histórica.
     */
    @Test
    void mutacionSinCsrfQuedaDenegada() throws Exception {
        Csrf previo = csrf(null);
        assertEmpty(post("/api/v1/sesion", form("consulta-demo", PASSWORD) + "&otp=" + totp.codeFor("consulta-demo", fixtureNow), previo.cookie(), null), 403);
        String sesion = entrar("consulta-demo", PASSWORD);
        assertEmpty(post("/api/v1/sesion/logout", "", sesion, null), 403);
        assertEmpty(get("/api/v1/sesion", sesion), 204);
        String publica = rit(81);
        assertEmpty(send(request("/api/v1/modelo/causas", sesion)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"rit\":\"" + publica + "\",\"caratula\":\"CSRF\"}"))
                .build()), 403);
    }

    @Test
    void pesquisaSoloDelAuditor() throws Exception {
        assertEmpty(auditoria(entrar("consulta-demo", PASSWORD)), 403);
        assertThat(auditoria(entrar("auditor-demo", AUDITOR_PASSWORD)).statusCode()).isNotEqualTo(403);
    }

    @Test
    void auditoriaPersistidaIncluyeOperacionYContexto() throws Exception {
        String rit = rit(95);
        crear(rit);
        var respuesta = jsonGet("/api/v1/modelo/causas?rit=" + rit, entrar("consulta-demo", PASSWORD));
        assertThat(respuesta.statusCode()).isEqualTo(200);
        Number eventos = jdbc.sql("""
                SELECT COUNT(*) FROM auditoria_seguridad
                WHERE accion = 'MODEL_CAUSA_CONSULTADA'
                  AND resultado = 'PERMIT'
                  AND ip_origen IS NOT NULL
                  AND agente IS NOT NULL
                """).query(Number.class).single();
        assertThat(eventos.longValue()).isGreaterThan(0);
    }

    @Test
    void auditoriaPersistidaIncluyeLoginFallidoExitosoYLogout() throws Exception {
        Csrf token = csrf(null);
        assertEmpty(post("/api/v1/sesion", form("consulta-demo", "clave-incorrecta") + "&otp=000000",
                token.cookie(), token), 401);
        String sesion = entrar("consulta-demo", PASSWORD);
        assertEmpty(jsonPost("/api/v1/sesion/logout", "", sesion), 204);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM auditoria_seguridad WHERE accion = 'SESSION_LOGIN_FAILED' AND resultado = 'DENY'")
                .query(Number.class).single().longValue()).isGreaterThan(0);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM auditoria_seguridad WHERE accion = 'SESSION_LOGIN_SUCCEEDED' AND resultado = 'PERMIT'")
                .query(Number.class).single().longValue()).isGreaterThan(0);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM auditoria_seguridad WHERE accion = 'SESSION_LOGOUT' AND resultado = 'PERMIT'")
                .query(Number.class).single().longValue()).isGreaterThan(0);
    }

    @Test
    void denegacionAnonimaQuedaEnLaBitacora() throws Exception {
        assertEmpty(get("/api/v1/modelo/permisos", null), 401);
        Number eventos = jdbc.sql("""
                SELECT COUNT(*) FROM auditoria_seguridad
                WHERE accion = 'ACCESS_DENIED' AND resultado = 'DENY'
                  AND ocurrido_en IS NOT NULL
                """).query(Number.class).single();
        assertThat(eventos.longValue()).isGreaterThan(0);
    }

    @Test
    void falloForzadoDeAuditoriaRevierteGrant() throws Exception {
        String rit = rit(96);
        crear(rit);
        assertThat(json(jsonPost("/api/v1/modelo/reservas", "{\"rit\":\"" + rit + "\"}",
                entrar("tribunal-demo", TRIBUNAL_PASSWORD))).getString("clasificacion")).isEqualTo("RESERVADO");
        String destino = "lector-laboral";
        Number antes = jdbc.sql("SELECT COUNT(*) FROM delegacion_causa WHERE rit = :rit AND beneficiario = :usuario")
                .param("rit", rit).param("usuario", destino).query(Number.class).single();
        System.setProperty("poc.audit.force-failure", "true");
        try {
            assertThat(jsonPost("/api/v1/modelo/autorizaciones",
                    "{\"rit\":\"" + rit + "\",\"beneficiario\":\"" + destino
                            + "\",\"minutos\":30,\"motivo\":\"rollback\"}",
                    entrar("seguridad-demo", SEGURIDAD_PASSWORD)).statusCode()).isEqualTo(503);
        } finally {
            System.clearProperty("poc.audit.force-failure");
        }
        Number despues = jdbc.sql("SELECT COUNT(*) FROM delegacion_causa WHERE rit = :rit AND beneficiario = :usuario")
                .param("rit", rit).param("usuario", destino).query(Number.class).single();
        assertThat(despues).isEqualTo(antes);
    }

    /**
     * Propósito: dejar una causa sintética creada por el ingresador antes de las aserciones del caso.
     * Detalle: entra como ingresador, envía RIT y carátula y exige 201. El cuerpo puede traer los metadatos operativos.
     * Observación: el tribunal sale de la cuenta, no del cuerpo; no comprueba el texto de la carátula.
     */
    private void crear(String rit) throws Exception {
        var alta = jsonPost("/api/v1/modelo/causas",
                "{\"rit\":\"" + rit + "\",\"caratula\":\"" + CARATULA + "\"}",
                entrar("ingresador-demo", INGRESADOR_PASSWORD));
        assertThat(alta.statusCode()).isEqualTo(201);
    }

    private String causaIdPorRit(String esperado) throws Exception {
        var filas = jdbc.sql("""
                SELECT cv.id_causa, cv.rit_cifrado, cv.rit_nonce, cv.version_clave
                FROM causa_version cv JOIN causa c ON c.id_causa = cv.id_causa
                WHERE c.id_version_vigente = cv.id_causa_version
                """).query((row, index) -> new Object[] {row.getString("id_causa"), row.getBytes("rit_cifrado"),
                        row.getBytes("rit_nonce"), row.getInt("version_clave")}).list();
        for (Object[] fila : filas) {
            byte[] claro = reservado.abrir("rit", (byte[]) fila[2], (byte[]) fila[1], (int) fila[3]);
            try {
                if (esperado.equals(new String(claro, StandardCharsets.UTF_8))) {
                    return (String) fila[0];
                }
            } finally {
                java.util.Arrays.fill(claro, (byte) 0);
            }
        }
        throw new AssertionError("No se encontró la causa sintética " + esperado);
    }

    private int secuenciaPermiso = 600;

    private void asignar(String rol, String... permisos) {
        for (String permiso : permisos) {
            jdbc.sql("""
                    INSERT INTO rol_permiso (id_rol_permiso, id_rol, id_permiso, inicio, asignador)
                    SELECT :id, r.id_rol, p.id_permiso, TIMESTAMP '2026-01-01 00:00:00', :asignador
                    FROM rol r, permiso p
                    WHERE r.codigo = :rol AND p.codigo = :permiso
                    """).param("id", fijo(secuenciaPermiso++)).param("asignador", fijo(255))
                    .param("rol", rol).param("permiso", permiso).update();
        }
    }

    private void cuenta(int id, String usuario, int rol, int ambito, Integer tribunal, String semilla, OffsetDateTime inicio) {
        String usuarioId = fijo(id);
        insertarUsuario(usuarioId, usuario, "ACTIVO", inicio);
        jdbc.sql("""
                INSERT INTO usuario_rol (id_usuario_rol, id_usuario, id_rol, id_ambito, inicio, asignador)
                VALUES (:id, :usuario, :rol, :ambito, :inicio, :asignador)
                """).param("id", fijo(300 + id)).param("usuario", usuarioId).param("rol", fijo(rol))
                .param("ambito", fijo(ambito)).param("inicio", inicio).param("asignador", semilla).update();
        if (tribunal != null) {
            jdbc.sql("""
                    INSERT INTO usuario_tribunal (id_usuario_tribunal, id_usuario, id_tribunal, inicio, asignador)
                    VALUES (:id, :usuario, :tribunal, :inicio, :asignador)
                    """).param("id", fijo(400 + id)).param("usuario", usuarioId).param("tribunal", fijo(tribunal))
                    .param("inicio", inicio).param("asignador", semilla).update();
        }
    }

    private void insertarUsuario(String id, String subject, String estado, OffsetDateTime inicio) {
        jdbc.sql("""
                INSERT INTO usuario (id_usuario, proveedor, subject, estado, creado_en)
                VALUES (:id, 'POC', :subject, :estado, :inicio)
                """).param("id", id).param("subject", subject).param("estado", estado).param("inicio", inicio).update();
    }

    private void pareja(int id, int tribunal, int competencia, String semilla, OffsetDateTime inicio) {
        jdbc.sql("""
                INSERT INTO tribunal_competencia (id_tribunal_competencia, id_tribunal, id_competencia, inicio, asignador)
                VALUES (:id, :tribunal, :competencia, :inicio, :asignador)
                """).param("id", fijo(id)).param("tribunal", fijo(tribunal)).param("competencia", fijo(competencia))
                .param("inicio", inicio).param("asignador", semilla).update();
    }

    private void ambito(int id, int tribunal, int competencia, OffsetDateTime inicio) {
        jdbc.sql("""
                INSERT INTO ambito (id_ambito, tipo, id_tribunal, id_competencia, inicio)
                VALUES (:id, 'TRIBUNAL', :tribunal, :competencia, :inicio)
                """).param("id", fijo(id)).param("tribunal", fijo(tribunal)).param("competencia", fijo(competencia))
                .param("inicio", inicio).update();
    }

    private void estado(int id, String codigo) {
        jdbc.sql("INSERT INTO estado_causa (id_estado_causa, codigo, descripcion) VALUES (:id, :codigo, :codigo)")
                .param("id", fijo(id)).param("codigo", codigo).update();
    }

    private void clasificacion(int id, String codigo) {
        jdbc.sql("INSERT INTO clasificacion_seguridad (id_clasificacion, codigo, descripcion) VALUES (:id, :codigo, :codigo)")
                .param("id", fijo(id)).param("codigo", codigo).update();
    }

    private void clave(int id, String codigo) {
        jdbc.sql("""
                INSERT INTO clave_referencia (id_clave, codigo, proposito, proveedor, mount, identidad_clave, ambiente, estado)
                VALUES (:id, :codigo, :codigo, 'OPENBAO', 'transit', :codigo, 'LABORATORIO', 'ACTIVA')
                """).param("id", fijo(id)).param("codigo", codigo).update();
    }

    /** IDs sintéticos estables para pruebas del modelo textual UUID. */
    private static String fijo(int valor) {
        return "00000000-0000-0000-0000-%012d".formatted(valor);
    }

    private String entrar(String usuario, String clave) throws Exception {
        fixtureNow.updateAndGet(ahora -> ahora.plus(Duration.ofMinutes(2)));
        Csrf token = csrf(null);
        var login = post("/api/v1/sesion", form(usuario, clave) + "&otp=" + totp.codeFor(usuario, fixtureNow), token.cookie(), token);
        assertEmpty(login, 204);
        return cookie(login);
    }

    /**
     * Propósito: consultar la bitácora con el encabezado de mismo origen que el filtro de exportación exige.
     * Detalle: arma el GET de eventos con la sesión y los tres encabezados Sec-Fetch y devuelve la respuesta.
     * Observación: sin esos encabezados el filtro responde 403 antes de evaluar el permiso de auditor.
     */
    private HttpResponse<String> auditoria(String sesion) throws Exception {
        var request = request("/api/v1/auditoria/eventos", sesion)
                .header("Sec-Fetch-Site", "same-origin")
                .header("Sec-Fetch-Mode", "cors")
                .header("Sec-Fetch-Dest", "empty");
        return send(request.GET().build());
    }

    private HttpResponse<String> jsonGet(String path, String sesion) throws Exception {
        return get(path, sesion);
    }

    private HttpResponse<String> jsonPost(String path, String body, String sesion) throws Exception {
        Csrf token = csrf(sesion);
        var request = request(path, sesion).header("Content-Type", "application/json").header(token.header(), token.token());
        return send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private HttpResponse<String> get(String path, String sesion) throws Exception {
        return send(request(path, sesion).GET().build());
    }

    private HttpResponse<String> post(String path, String body, String sesion, Csrf token) throws Exception {
        var request = request(path, sesion).header("Content-Type", "application/x-www-form-urlencoded");
        if (token != null) {
            request.header(token.header(), token.token());
        }
        return send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private Csrf csrf(String sesion) throws Exception {
        var response = get("/api/v1/csrf", sesion);
        assertThat(response.statusCode()).isEqualTo(200);
        var body = new JSONObject(response.body());
        return new Csrf(body.getString("headerName"), body.getString("token"), sesion == null ? cookie(response) : sesion);
    }

    private String cookie(HttpResponse<String> response) {
        return response.headers().allValues("Set-Cookie").stream()
                .filter(value -> value.startsWith("__Host-UNIJUD="))
                .findFirst().orElseThrow().split(";", 2)[0];
    }

    private HttpRequest.Builder request(String path, String sesion) {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(15))
                .header("User-Agent", "unijud-test/1.0")
                .header("X-Device-Reference", "device-fixture-modelo");
        if (sesion != null) {
            request.header("Cookie", sesion);
        }
        return request;
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        try (var client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static JSONObject json(HttpResponse<String> response) throws Exception {
        assertThat(response.statusCode()).isBetween(200, 299);
        assertThat(response.headers().firstValue("Cache-Control")).hasValueSatisfying(valor -> assertThat(valor).contains("no-store"));
        return new JSONObject(response.body());
    }

    private static void assertEmpty(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).isEmpty();
    }

    private static String form(String usuario, String clave) {
        return "username=" + URLEncoder.encode(usuario, StandardCharsets.UTF_8)
                + "&password=" + URLEncoder.encode(clave, StandardCharsets.UTF_8);
    }

    private static String llaveEstable() {
        byte[] key = new byte[32];
        for (int indice = 0; indice < key.length; indice++) {
            key[indice] = (byte) (0x30 + (indice % 16));
        }
        return Base64.getEncoder().encodeToString(key);
    }

    private record Csrf(String header, String token, String cookie) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class TimeConfiguration {
        @Bean
        AtomicReference<Instant> fixtureNow() {
            return new AtomicReference<>(Instant.parse("2026-06-01T12:00:00Z"));
        }

        @Bean
        @Primary
        Clock fixtureClock(AtomicReference<Instant> fixtureNow) {
            return new Clock() {
                @Override
                public ZoneId getZone() {
                    return ZoneOffset.UTC;
                }

                @Override
                public Clock withZone(ZoneId zone) {
                    return Clock.fixed(instant(), zone);
                }

                @Override
                public Instant instant() {
                    return fixtureNow.get();
                }
            };
        }
    }
}
