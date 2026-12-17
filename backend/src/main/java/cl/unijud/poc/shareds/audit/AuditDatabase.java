package cl.unijud.poc.shareds.audit;

import cl.unijud.poc.shareds.support.DatabaseVendor;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

final class AuditDatabase {
    static final String WRITER = "AUDIT_WRITER";
    static final String READER = "AUDIT_READER";
    static final String OWNER = "AUDIT_OWNER";

    private AuditDatabase() {}

    /**
     * Propósito: crear el datasource Oracle usado por la bitácora segregada.
     * Detalle: valida que la URL sea Oracle y configura driver, usuario y secreto recibidos.
     * Observación: el parámetro de ruta se conserva por compatibilidad, pero no habilita una base embebida.
     */
    static DriverManagerDataSource connect(String jdbcUrl, String path, String username, String password, boolean existingOnly) {
        return oracleDataSource(jdbcUrl, username, password);
    }

    /**
     * Propósito: resolver la URL efectiva de la bitácora.
     * Detalle: devuelve la URL Oracle explícita o una cadena vacía cuando falta configuración.
     * Observación: no construye URLs H2 ni deriva destinos desde rutas locales.
     */
    static String configuredUrl(String jdbcUrl, String path) {
        return jdbcUrl == null ? "" : jdbcUrl;
    }

    /**
     * Propósito: identificar el motor configurado para la bitácora.
     * Detalle: normaliza la URL efectiva y delega la clasificación a DatabaseVendor.
     * Observación: el backend admite únicamente Oracle.
     */
    static DatabaseVendor vendor(String jdbcUrl, String path) {
        return DatabaseVendor.fromJdbcUrl(configuredUrl(jdbcUrl, path));
    }

    /**
     * Propósito: construir el datasource Oracle con configuración segura.
     * Detalle: exige URL Oracle sin parámetros ambiguos, fija el driver y aplica credenciales segregadas.
     * Observación: una URL inválida detiene la inicialización en lugar de degradar a otro motor.
     */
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
