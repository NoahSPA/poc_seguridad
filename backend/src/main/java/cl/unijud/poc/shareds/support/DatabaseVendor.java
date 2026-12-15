package cl.unijud.poc.shareds.support;

import java.sql.Connection;
import java.sql.SQLException;

public enum DatabaseVendor {
    H2,
    ORACLE;

    public static DatabaseVendor fromJdbcUrl(String url) {
        if (url == null) {
            return H2;
        }
        String normalized = url.toLowerCase();
        if (normalized.contains(":oracle:")) {
            return ORACLE;
        }
        return H2;
    }

    public static DatabaseVendor fromConnection(Connection connection) throws SQLException {
        return fromJdbcUrl(connection.getMetaData().getURL());
    }

    public static boolean isInMemory(String jdbcUrl) {
        return jdbcUrl != null && jdbcUrl.regionMatches(true, 0, "jdbc:h2:mem:", 0, "jdbc:h2:mem:".length());
    }
}