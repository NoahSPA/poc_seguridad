package cl.unijud.poc.shareds.audit;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;

public final class CryptoLab {
    private static final String URL = "jdbc:oracle:thin:@//127.0.0.1:1521/CRYPTOPDB";
    private static final Path CREDENTIALS = Path.of("/lab-secrets");

    public static void main(String[] args) {
        try {
            if (args.length != 1) throw new IllegalArgumentException();
            switch (args[0]) {
                case "migrate" -> migrate();
                case "audit" -> provisionAudit();
                case "verify" -> verify();
                default -> throw new IllegalArgumentException();
            }
        } catch (Exception failure) {
            // Numeric Oracle status is safe. Never print exception messages, SQL or passwords.
            System.err.println("LAB-" + (args.length == 1 ? args[0] : "COMMAND") + "-FAILED "
                    + failure.getClass().getSimpleName()
                    + (failure instanceof SQLException sql ? " ORA-" + sql.getErrorCode() : ""));
            System.exit(1);
        }
    }

    private static String password(String user) throws Exception {
        return Files.readString(CREDENTIALS.resolve(user)).strip();
    }

    private static Connection connect(String user) throws Exception {
        var connection = DriverManager.getConnection(URL, user, password(user));
        try {
            if (!"CRYPTOPDB".equals(text(connection, "SELECT SYS_CONTEXT('USERENV','CON_NAME') FROM dual"))
                    || !user.equals(text(connection, "SELECT SYS_CONTEXT('USERENV','SESSION_USER') FROM dual"))) {
                throw new IllegalStateException();
            }
            return connection;
        } catch (Exception failure) {
            connection.close();
            throw failure;
        }
    }

    private static Flyway flyway() throws Exception {
        return Flyway.configure()
                .dataSource(URL, "JUDICIAL_OWNER", password("JUDICIAL_OWNER"))
                .locations("classpath:db/migration-oracle")
                .defaultSchema("JUDICIAL_OWNER")
                .cleanDisabled(true)
                .validateOnMigrate(true)
                .load();
    }

    private static void migrate() throws Exception {
        try (var ignored = connect("JUDICIAL_OWNER")) {
            var migration = flyway().migrate();
            System.out.println("FLYWAY-EXECUTED=" + migration.migrationsExecuted);
            verifyMigrations();
        }
    }

    private static void verifyMigrations() throws Exception {
        var configured = flyway();
        configured.validate();
        var info = configured.info();
        if (info.applied().length != 6 || info.pending().length != 0
                || !"6".equals(info.current().getVersion().getVersion())) {
            throw new IllegalStateException();
        }
        System.out.println("FLYWAY-VALIDATED=V1-V6");
    }

    private static void provisionAudit() throws Exception {
        try (var ignored = connect("AUDIT_OWNER")) {
            AuditProvisioning.provision(URL, "", password("AUDIT_OWNER"), password("AUDIT_WRITER"),
                    password("AUDIT_READER"));
        }
        try (var reader = connect("AUDIT_READER")) {
            if ("0".equals(text(reader, "SELECT COUNT(*) FROM evento_auditoria"
                    + " WHERE id='e30b301f-d02b-4d1f-ab23-4f30ce065ad4'"))) {
                try (var writer = connect("AUDIT_WRITER")) {
                    execute(writer, "INSERT INTO evento_auditoria"
                            + " (id,ocurrido_en,solicitud_id,usuario,sesion_ref,accion,resultado,politica,ip)"
                            + " VALUES ('e30b301f-d02b-4d1f-ab23-4f30ce065ad4',SYSTIMESTAMP,"
                            + "'3446c852-a302-4093-9feb-6219d8cf3280','lab','b87028f9-70ab-4d4d-82da-0323b65da62e',"
                            + "'LAB_PROBE','OK','lab','127.0.0.1')");
                }
            }
        }
        System.out.println("AUDIT-PROVISIONED");
    }

    private static void verify() throws Exception {
        verifyMigrations();
        try (var db = connect("UNIJUD_APP")) {
            execute(db, "ALTER SESSION SET CURRENT_SCHEMA=JUDICIAL_OWNER");
            require(db, "SELECT COUNT(*) FROM causa_publica WHERE rit IN ('C-100-2026','O-200-2026')", "2");
            require(db, "SELECT COUNT(*) FROM causa_restringida WHERE rit='C-310-2026'", "1");
            require(db, "SELECT escritor FROM CRYPTO_OWNER.CRYPTO_CASO WHERE rit='C-310-2026'", "lector-civil");
            require(db, "SELECT estado FROM CRYPTO_OWNER.CRYPTO_ACTIVACION WHERE id=1", "CLOSED");
            db.setAutoCommit(false);
            try {
                execute(db, "INSERT INTO causa_rit(rit) VALUES ('C-9989-2026')");
                execute(db, "INSERT INTO causa_publica(rit,tipo_procedimiento,tribunal,estado)"
                        + " VALUES ('C-9989-2026','CIVIL','PRUEBA-CRIPTO','ACTIVA')");
            } finally {
                db.rollback();
            }
            denied(db, "UPDATE causa_publica SET estado=estado WHERE 1=0", 1031, 942);
            require(db, "SELECT COUNT(*) FROM session_privs WHERE privilege IN ('CREATE TABLE','CREATE ANY TABLE')", "0");
            denied(db, "SELECT COUNT(*) FROM documento_reservado", 1031, 942);
            denied(db, "SELECT COUNT(*) FROM AUDIT_OWNER.EVENTO_AUDITORIA", 1031, 942);
            denied(db, "INSERT INTO CRYPTO_OWNER.CRYPTO_DOCUMENTO"
                    + " (doc_id,version_contenido,formato,alias_kek,version_kek,dek_envuelta,nonce,contenido,solicitud,decision_id)"
                    + " VALUES ('564399af-d7e4-485e-a5f7-99d46bbb2db1',1,1,'unijud-reservados',1,'fixture',"
                    + " HEXTORAW('000000000000000000000000'),EMPTY_BLOB(),"
                    + "'c93dfa23-8aff-40aa-bd98-d0460e7aa9f2','714aef5e-9ea7-42f0-b225-4e1b6b65a2e3')", 20038);
            System.out.println("JUDICIAL-RUNTIME-ALLOW-AND-DENY");
        }
        try (var db = connect("AUDIT_WRITER")) {
            denied(db, "SELECT COUNT(*) FROM evento_auditoria", 1031, 942);
            denied(db, "DELETE FROM evento_auditoria WHERE 1=0", 1031, 942);
            denied(db, "UPDATE evento_auditoria SET politica=politica WHERE 1=0", 1031, 942);
            System.out.println("AUDIT-WRITER-ALLOW-AND-DENY");
        }
        try (var db = connect("AUDIT_READER")) {
            require(db, "SELECT COUNT(*) FROM evento_auditoria WHERE id='e30b301f-d02b-4d1f-ab23-4f30ce065ad4'"
                    + " AND accion='LAB_PROBE' AND resultado='OK'", "1");
            denied(db, "INSERT INTO evento_auditoria (id) SELECT 'denied' FROM dual WHERE 1=0", 1031, 942);
            denied(db, "DELETE FROM evento_auditoria WHERE 1=0", 1031, 942);
            System.out.println("AUDIT-READER-ALLOW-AND-DENY");
        }
        try (var db = connect("CRYPTO_REWRAP")) {
            require(db, "SELECT COUNT(*) FROM CRYPTO_OWNER.CRYPTO_REWRAP_METADATA WHERE 1=0", "0");
            execute(db, "UPDATE CRYPTO_OWNER.CRYPTO_REWRAP_METADATA SET revision=revision WHERE 1=0");
            denied(db, "SELECT contenido FROM CRYPTO_OWNER.CRYPTO_DOCUMENTO WHERE 1=0", 1031, 942);
            denied(db, "DELETE FROM CRYPTO_OWNER.CRYPTO_REWRAP_METADATA WHERE 1=0", 1031, 942);
            denied(db, "SELECT COUNT(*) FROM JUDICIAL_OWNER.CAUSA_PUBLICA", 1031, 942);
            System.out.println("REWRAP-ALLOW-AND-DENY");
        }
    }

    private static void require(Connection db, String sql, String expected) throws SQLException {
        if (!expected.equals(text(db, sql))) throw new IllegalStateException();
    }

    private static String text(Connection db, String sql) throws SQLException {
        try (var statement = db.createStatement(); var result = statement.executeQuery(sql)) {
            if (!result.next()) throw new IllegalStateException();
            return result.getString(1);
        }
    }

    private static void execute(Connection db, String sql) throws SQLException {
        try (var statement = db.createStatement()) {
            statement.execute(sql);
        }
    }

    private static void denied(Connection db, String sql, int... reasons) throws SQLException {
        try {
            execute(db, sql);
        } catch (SQLException error) {
            for (int code : reasons) {
                if (error.getErrorCode() == code) return;
            }
            throw error;
        }
        throw new IllegalStateException();
    }
}
