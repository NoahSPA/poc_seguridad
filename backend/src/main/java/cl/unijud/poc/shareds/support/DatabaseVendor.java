package cl.unijud.poc.shareds.support;

import java.sql.Connection;
import java.sql.SQLException;

public enum DatabaseVendor {
    ORACLE;

    public static DatabaseVendor fromJdbcUrl(String url) {
        if (url == null) {
            return ORACLE;
        }
        String normalized = url.toLowerCase();
        if (normalized.contains(":oracle:")) {
            return ORACLE;
        }
        throw new IllegalArgumentException("Solo Oracle está soportado por el backend.");
    }

    public static DatabaseVendor fromConnection(Connection connection) throws SQLException {
        return fromJdbcUrl(connection.getMetaData().getURL());
    }

}
