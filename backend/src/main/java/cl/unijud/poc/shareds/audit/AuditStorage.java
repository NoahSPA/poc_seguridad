package cl.unijud.poc.shareds.audit;

import java.util.function.Supplier;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Persistencia única del modelo centralizado UNIJUD_APP. */
@Component
public class AuditStorage {
    private final JdbcClient jdbc;
    private final TransactionTemplate transactions;

    /**
     * Propósito: unificar lectura, escritura y transacción sobre el mismo origen de datos.
     * Detalle: guarda el cliente JDBC y crea una plantilla transaccional con el administrador del origen recibido.
     * Observación: no abre una cuenta distinta para leer y escribir.
     */
    AuditStorage(JdbcClient jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    /**
     * Propósito: indicar si la bitácora puede intentar una escritura.
     * Detalle: responde siempre verdadero porque el almacén usa el mismo origen configurado.
     * Observación: no comprueba conectividad; un fallo real se detecta al insertar.
     */
    public boolean writableConfigured() { return true; }

    /**
     * Propósito: entregar el cliente JDBC de escritura de la bitácora.
     * Detalle: devuelve el mismo cliente recibido en el constructor.
     * Observación: no hay un cliente de escritura separado del de lectura.
     */
    public JdbcClient writer() { return jdbc; }

    /**
     * Propósito: entregar el cliente JDBC de lectura de la bitácora.
     * Detalle: devuelve el mismo cliente recibido en el constructor.
     * Observación: no restringe columnas ni aplica un rol de solo lectura propio.
     */
    JdbcClient reader() { return jdbc; }

    /**
     * Propósito: ejecutar una operación de persistencia dentro de una transacción.
     * Detalle: abre la transacción, invoca el proveedor y devuelve su resultado.
     * Observación: si la operación lanza, la transacción no confirma; no reintenta.
     */
    public <T> T atomically(Supplier<T> operation) { return transactions.execute(status -> operation.get()); }
}
