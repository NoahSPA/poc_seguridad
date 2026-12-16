package cl.unijud.poc.shareds.audit;

import cl.unijud.poc.shareds.support.DatabaseVendor;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

final class AuditDatabase {
    static final String WRITER = "AUDIT_WRITER";
    static final String READER = "AUDIT_READER";
    static final String OWNER = "AUDIT_OWNER";

    private AuditDatabase() {}

    static DriverManagerDataSource connect(String jdbcUrl, String path, String username, String password, boolean existingOnly) {
        return oracleDataSource(jdbcUrl, username, password);
    }

    static String configuredUrl(String jdbcUrl, String path) {
        return jdbcUrl == null ? "" : jdbcUrl;
    }

    static DatabaseVendor vendor(String jdbcUrl, String path) {
        return DatabaseVendor.fromJdbcUrl(configuredUrl(jdbcUrl, path));
    }

    private static DriverManagerDataSource oracleDataSource(String jdbcUrl, String username, String password) {
        if (jdbcUrl == null || jdbcUrl.isBlank() || !jdbcUrl.toLowerCase().contains(":oracle:") || jdbcUrl.indexOf(';') >= 0) {
            throw new IllegalArgumentException("Configura POC_AUDIT_JDBC_URL para la bitácora Oracle.");
        }
        var source = new DriverManagerDataSource();
        source.setDriverClassName("oracle.jdbc.OracleDriver");
        source.setUrl(jdbcUrl);
        source.setUsername(username);
        source.setPassword(password);
        return source;
    }

}
