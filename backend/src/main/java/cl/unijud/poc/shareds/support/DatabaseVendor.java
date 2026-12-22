package cl.unijud.poc.shareds.support;

import java.sql.Connection;
import java.sql.SQLException;

public enum DatabaseVendor {
    ORACLE;

    /**
     * Propósito: reconocer el motor de base de datos a partir de la URL JDBC.
     * Detalle: si la URL es nula o contiene el indicador de Oracle, devuelve ORACLE; en cualquier otro caso rechaza el arranque.
     * Observación: no distingue otros motores; una URL ajena a Oracle cierra con error y no elige un valor por defecto distinto.
     */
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

    /**
     * Propósito: reconocer el motor a partir de una conexión ya abierta.
     * Detalle: lee la URL de los metadatos de la conexión y delega la decisión en fromJdbcUrl.
     * Observación: un fallo al leer metadatos se propaga como SQLException y no se traduce a un motor supuesto.
     */
    public static DatabaseVendor fromConnection(Connection connection) throws SQLException {
        return fromJdbcUrl(connection.getMetaData().getURL());
    }

}
