package cl.unijud.poc.shareds.audit;

import java.util.function.Supplier;

import cl.unijud.poc.shareds.support.DatabaseVendor;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class AuditStorage {
    private final boolean oracle;
    private final HikariDataSource writable;
    private final JdbcClient writer;
    private final JdbcClient reader;
    private final TransactionTemplate transactions;

    AuditStorage(@Value("${POC_AUDIT_JDBC_URL:}") String jdbcUrl,
            @Value("${POC_AUDIT_DB_PATH:}") String path,
            @Value("${POC_AUDIT_DB_WRITER_PASSWORD:}") String writerPassword,
            @Value("${POC_AUDIT_DB_READER_PASSWORD:}") String readerPassword,
            @Value("${POC_AUDIT_VERIFY_ON_STARTUP:false}") boolean verifyOnStartup) {
        oracle = AuditDatabase.vendor(jdbcUrl, path) == DatabaseVendor.ORACLE;
        boolean configured = configured(jdbcUrl, path, writerPassword, readerPassword);
        reader = !configured || readerPassword.isBlank() ? null
                : JdbcClient.create(AuditDatabase.connect(jdbcUrl, path, AuditDatabase.READER, readerPassword, true));
        if (verifyOnStartup) {
            verifyReadiness(jdbcUrl, path, writerPassword);
        }
        writable = !configured || writerPassword.isBlank() ? null : writerPool(jdbcUrl, path, writerPassword);
        writer = writable == null ? null : JdbcClient.create(writable);
        transactions = writable == null ? null : new TransactionTemplate(new DataSourceTransactionManager(writable));
    }

    private static boolean configured(String jdbcUrl, String path, String writerPassword, String readerPassword) {
        if (AuditDatabase.vendor(jdbcUrl, path) == DatabaseVendor.ORACLE) {
            return !jdbcUrl.isBlank() && !writerPassword.isBlank() && !readerPassword.isBlank();
        }
        return !path.isBlank() && !writerPassword.isBlank() && !readerPassword.isBlank();
    }

    private void verifyReadiness(String jdbcUrl, String path, String writerPassword) {
        if (writerPassword.isBlank() || reader == null) {
            throw unavailable();
        }
        var vendor = AuditDatabase.vendor(jdbcUrl, path);
        var checkWriter = JdbcClient.create(AuditDatabase.connect(jdbcUrl, path, AuditDatabase.WRITER, writerPassword, true));
        try {
            reader.sql("SELECT delegacion_id FROM evento_auditoria WHERE 1 = 0").query().listOfRows();
            checkWriter.sql("SELECT excepcional FROM delegacion_causa WHERE 1 = 0").query().listOfRows();
            checkWriter.sql("SELECT delegacion_id FROM revocacion_delegacion WHERE 1 = 0").query().listOfRows();
            if (vendor == DatabaseVendor.ORACLE) {
                checkWriter.sql("""
                        INSERT INTO evento_auditoria (id) SELECT NULL FROM dual WHERE 1 = 0
                        """).update();
                checkWriter.sql("INSERT INTO delegacion_causa (id) SELECT NULL FROM dual WHERE 1 = 0").update();
                checkWriter.sql("INSERT INTO revocacion_delegacion (delegacion_id) SELECT NULL FROM dual WHERE 1 = 0").update();
            } else {
                checkWriter.sql("INSERT INTO evento_auditoria (id) SELECT CAST(NULL AS UUID) WHERE FALSE").update();
                checkWriter.sql("INSERT INTO delegacion_causa (id) SELECT CAST(NULL AS UUID) WHERE FALSE").update();
                checkWriter.sql("INSERT INTO revocacion_delegacion (delegacion_id) SELECT CAST(NULL AS UUID) WHERE FALSE").update();
            }
        } catch (DataAccessException error) {
            throw new IllegalStateException("No se pudo validar el acceso a la bitácora al iniciar.", error);
        }
    }

    private static HikariDataSource writerPool(String jdbcUrl, String path, String password) {
        var source = new HikariDataSource();
        source.setPoolName("unijud-audit-writer");
        source.setDataSource(AuditDatabase.connect(jdbcUrl, path, AuditDatabase.WRITER, password, true));
        if (AuditDatabase.vendor(jdbcUrl, path) == DatabaseVendor.ORACLE) {
            source.setConnectionInitSql("ALTER SESSION SET COMMIT_WRITE='IMMEDIATE,WAIT'");
        }
        source.setInitializationFailTimeout(-1);
        return source;
    }

    @PreDestroy
    void closeWriter() {
        if (writable != null) {
            writable.close();
        }
    }

    public boolean writableConfigured() {
        return writer != null;
    }

    boolean usesOracle() {
        return oracle;
    }

    public JdbcClient writer() {
        if (writer == null) {
            throw unavailable();
        }
        return writer;
    }

    JdbcClient reader() {
        if (reader == null) {
            throw unavailable();
        }
        return reader;
    }

    public <T> T atomically(Supplier<T> operation) {
        if (transactions == null) {
            throw unavailable();
        }
        return transactions.execute(status -> operation.get());
    }

    private static DataAccessResourceFailureException unavailable() {
        return new DataAccessResourceFailureException("Almacén de auditoría y delegaciones no configurado.");
    }
}
