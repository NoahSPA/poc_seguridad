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

    AuditStorage(JdbcClient jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    public boolean writableConfigured() { return true; }
    public JdbcClient writer() { return jdbc; }
    JdbcClient reader() { return jdbc; }
    public <T> T atomically(Supplier<T> operation) { return transactions.execute(status -> operation.get()); }
}
