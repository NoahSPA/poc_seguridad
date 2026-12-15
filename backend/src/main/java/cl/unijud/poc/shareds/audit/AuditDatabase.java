package cl.unijud.poc.shareds.audit;

import java.nio.file.Path;

import cl.unijud.poc.shareds.support.DatabaseVendor;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

final class AuditDatabase {
    static final String WRITER = "AUDIT_WRITER";
    static final String READER = "AUDIT_READER";
    static final String OWNER = "AUDIT_OWNER";

    private AuditDatabase() {}

    static DriverManagerDataSource connect(String jdbcUrl, String path, String username, String password, boolean existingOnly) {
        if (DatabaseVendor.fromJdbcUrl(jdbcUrl) == DatabaseVendor.ORACLE) {
            return oracleDataSource(jdbcUrl, username, password);
        }
        return h2DataSource(path, username, password, existingOnly);
    }

    static String configuredUrl(String jdbcUrl, String path) {
        if (jdbcUrl != null && !jdbcUrl.isBlank()) {
            return jdbcUrl;
        }
        if (path == null || path.isBlank()) {
            return "";
        }
        String file = Path.of(path).toAbsolutePath().normalize().toString().replace('\\', '/');
        return "jdbc:h2:file:" + file + ";ACCESS_MODE_DATA=rws;WRITE_DELAY=0";
    }

    static DatabaseVendor vendor(String jdbcUrl, String path) {
        return DatabaseVendor.fromJdbcUrl(configuredUrl(jdbcUrl, path));
    }

    private static DriverManagerDataSource oracleDataSource(String jdbcUrl, String username, String password) {
        if (jdbcUrl.isBlank() || jdbcUrl.indexOf(';') >= 0) {
            throw new IllegalArgumentException("Configura POC_AUDIT_JDBC_URL para la bitácora Oracle.");
        }
        var source = new DriverManagerDataSource();
        source.setDriverClassName("oracle.jdbc.OracleDriver");
        source.setUrl(jdbcUrl);
        source.setUsername(username);
        source.setPassword(password);
        return source;
    }

    private static DriverManagerDataSource h2DataSource(String path, String username, String password, boolean existingOnly) {
        if (path.isBlank() || path.indexOf(';') >= 0) {
            throw new IllegalArgumentException("Configura una ruta local válida para la bitácora.");
        }
        String file = Path.of(path).toAbsolutePath().normalize().toString().replace('\\', '/');
        String url = "jdbc:h2:file:" + file + ";ACCESS_MODE_DATA=rws;WRITE_DELAY=0";
        if (existingOnly) {
            url += ";IFEXISTS=TRUE";
            if (!OWNER.equals(username)) {
                url += ";IGNORE_UNKNOWN_SETTINGS=TRUE";
            }
        }
        return new DriverManagerDataSource(url, username, password);
    }
}