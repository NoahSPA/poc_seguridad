package cl.unijud.poc.audit;

import java.sql.SQLException;

import cl.unijud.poc.support.DatabaseVendor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ScriptUtils;

public final class AuditProvisioning {
    private AuditProvisioning() {}

    public static void run() throws SQLException {
        provision(System.getenv().getOrDefault("POC_AUDIT_JDBC_URL", ""),
                System.getenv().getOrDefault("POC_AUDIT_DB_PATH", ""),
                System.getenv().getOrDefault("POC_AUDIT_DB_OWNER_PASSWORD", ""),
                System.getenv().getOrDefault("POC_AUDIT_DB_WRITER_PASSWORD", ""),
                System.getenv().getOrDefault("POC_AUDIT_DB_READER_PASSWORD", ""));
    }

    static void provision(String jdbcUrl, String path, String ownerPassword, String writerPassword, String readerPassword)
            throws SQLException {
        validatePasswords(ownerPassword, writerPassword, readerPassword);
        if (AuditDatabase.vendor(jdbcUrl, path) == DatabaseVendor.ORACLE) {
            provisionOracle(jdbcUrl, ownerPassword, writerPassword, readerPassword);
            return;
        }
        provisionH2(path, ownerPassword, writerPassword, readerPassword);
    }

    private static void validatePasswords(String ownerPassword, String writerPassword, String readerPassword) {
        var passwords = java.util.List.of(ownerPassword, writerPassword, readerPassword);
        if (passwords.stream().anyMatch(password -> password.isBlank() || password.length() < 20)
                || new java.util.HashSet<>(passwords).size() != passwords.size()) {
            throw new IllegalArgumentException("Define tres claves de auditoría distintas de al menos 20 caracteres.");
        }
    }

    private static void provisionH2(String path, String ownerPassword, String writerPassword, String readerPassword)
            throws SQLException {
        var owner = AuditDatabase.connect("", path, AuditDatabase.OWNER, ownerPassword, false);
        try (var connection = owner.getConnection(); var statement = connection.createStatement()) {
            statement.execute("SET WRITE_DELAY 0");
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/audit/schema.sql"));
        }
        var admin = JdbcClient.create(owner);
        admin.sql("CREATE USER IF NOT EXISTS AUDIT_WRITER PASSWORD :password").param("password", writerPassword).update();
        admin.sql("CREATE USER IF NOT EXISTS AUDIT_READER PASSWORD :password").param("password", readerPassword).update();
        grantAuditPrivileges(admin);
    }

    private static void provisionOracle(String jdbcUrl, String ownerPassword, String writerPassword, String readerPassword)
            throws SQLException {
        var owner = AuditDatabase.connect(jdbcUrl, "", AuditDatabase.OWNER, ownerPassword, true);
        if (!auditSchemaPresent(owner)) {
            try (var connection = owner.getConnection()) {
                ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/audit/schema-oracle.sql"));
            }
        }
        var admin = JdbcClient.create(owner);
        grantAuditPrivileges(admin);
        ensureSynonym(jdbcUrl, AuditDatabase.WRITER, writerPassword, "evento_auditoria");
        ensureSynonym(jdbcUrl, AuditDatabase.WRITER, writerPassword, "delegacion_causa");
        ensureSynonym(jdbcUrl, AuditDatabase.WRITER, writerPassword, "revocacion_delegacion");
        ensureSynonym(jdbcUrl, AuditDatabase.READER, readerPassword, "evento_auditoria");
        ensureSynonym(jdbcUrl, AuditDatabase.READER, readerPassword, "delegacion_causa");
        ensureSynonym(jdbcUrl, AuditDatabase.READER, readerPassword, "revocacion_delegacion");
    }

    private static boolean auditSchemaPresent(org.springframework.jdbc.datasource.DriverManagerDataSource owner) {
        Integer tables = JdbcClient.create(owner)
                .sql("SELECT COUNT(*) FROM user_tables WHERE table_name = 'EVENTO_AUDITORIA'")
                .query(Integer.class)
                .single();
        return tables != null && tables > 0;
    }

    private static void grantAuditPrivileges(JdbcClient admin) {
        admin.sql("GRANT INSERT ON evento_auditoria TO AUDIT_WRITER").update();
        admin.sql("GRANT SELECT ON evento_auditoria TO AUDIT_READER").update();
        admin.sql("GRANT SELECT, INSERT ON delegacion_causa TO AUDIT_WRITER").update();
        admin.sql("GRANT SELECT, INSERT ON revocacion_delegacion TO AUDIT_WRITER").update();
        admin.sql("GRANT SELECT ON delegacion_causa TO AUDIT_READER").update();
        admin.sql("GRANT SELECT ON revocacion_delegacion TO AUDIT_READER").update();
    }

    private static void ensureSynonym(String jdbcUrl, String username, String password, String table) {
        var user = AuditDatabase.connect(jdbcUrl, "", username, password, true);
        try {
            JdbcClient.create(user).sql("CREATE SYNONYM " + table + " FOR AUDIT_OWNER." + table).update();
        } catch (DataAccessException error) {
            if (!error.getMessage().contains("ORA-00955")) {
                throw error;
            }
        }
    }
}