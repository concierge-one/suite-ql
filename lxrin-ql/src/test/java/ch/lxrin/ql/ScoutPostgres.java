package ch.lxrin.ql;

import org.eclipse.scout.rt.platform.BEANS;
import org.eclipse.scout.rt.platform.Platform;
import org.eclipse.scout.rt.platform.context.RunContexts;
import org.eclipse.scout.rt.platform.transaction.TransactionScope;
import org.eclipse.scout.rt.platform.util.concurrent.Callables;
import org.eclipse.scout.rt.server.jdbc.ISqlService;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Statement;
import java.util.concurrent.Callable;

/** Starts PostgreSQL and the Scout platform once for all tests. */
final class ScoutPostgres {

    private static PostgreSQLContainer postgres;

    private ScoutPostgres() {}

    static synchronized void start() {
        if (postgres != null) {
            return;
        }
        postgres = new PostgreSQLContainer("postgres:17-alpine");
        postgres.start();
        System.setProperty("test.jdbc.url", postgres.getJdbcUrl());
        System.setProperty("test.jdbc.user", postgres.getUsername());
        System.setProperty("test.jdbc.password", postgres.getPassword());
        Platform.get().awaitPlatformStarted();
        inTransaction(() -> {
            try (Statement s = BEANS.get(ISqlService.class).getConnection().createStatement()) {
                s.execute("""
                        CREATE TABLE uc_text (text_nr BIGSERIAL PRIMARY KEY, text VARCHAR(200) NOT NULL, lang VARCHAR(2) NOT NULL);
                        CREATE SEQUENCE uc_uc_nr_seq;
                        CREATE TABLE uc (
                            uc_nr BIGINT PRIMARY KEY,
                            name VARCHAR(200) NOT NULL UNIQUE,
                            active BOOLEAN NOT NULL DEFAULT TRUE,
                            text_nr BIGINT REFERENCES uc_text,
                            status_uid BIGINT NOT NULL,
                            created_at TIMESTAMP NOT NULL DEFAULT now(),
                            changed_at TIMESTAMP,
                            version BIGINT NOT NULL DEFAULT 0);
                        CREATE TABLE role (role_nr BIGINT PRIMARY KEY, "user" VARCHAR(50) NOT NULL);
                        CREATE TABLE uc_role (uc_role_nr BIGSERIAL PRIMARY KEY, uc_nr BIGINT NOT NULL REFERENCES uc, role_nr BIGINT NOT NULL REFERENCES role);
                        """);
            }
            return null;
        });
    }

    static void truncate() {
        inTransaction(() -> {
            try (Statement s = BEANS.get(ISqlService.class).getConnection().createStatement()) {
                s.execute("TRUNCATE uc_role, uc, uc_text, role RESTART IDENTITY; ALTER SEQUENCE uc_uc_nr_seq RESTART");
            }
            return null;
        });
    }

    /** Runs the work in a new Scout transaction, committed at the end. */
    static <T> T inTransaction(Callable<T> work) {
        return RunContexts.empty().withTransactionScope(TransactionScope.REQUIRES_NEW).call(work::call);
    }

    /** Runs the work in a new Scout transaction. */
    static void inTransaction(Runnable work) {
        inTransaction(Callables.callable(work::run));
    }
}
