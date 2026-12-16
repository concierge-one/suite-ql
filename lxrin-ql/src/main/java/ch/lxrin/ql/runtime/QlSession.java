package ch.lxrin.ql.runtime;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A database session as seen by LxrinQL: one Scout transaction with its connection. Passed to the
 * {@link IQlDebugListener}s.
 */
public final class QlSession {

    private static final AtomicLong IDS = new AtomicLong();

    private final long id = IDS.incrementAndGet();
    private final Instant openedAt = Instant.now();
    private final String transaction;
    private final String connection;
    private final String thread = Thread.currentThread().getName();
    private final AtomicInteger statements = new AtomicInteger();

    /** Creates a session description. */
    public QlSession(String transaction, String connection) {
        this.transaction = transaction;
        this.connection = connection;
    }

    /** A number that identifies the session in log messages. */
    public long id() {
        return id;
    }

    /** When the session was opened. */
    public Instant openedAt() {
        return openedAt;
    }

    /** The Scout transaction. */
    public String transaction() {
        return transaction;
    }

    /** The JDBC connection. */
    public String connection() {
        return connection;
    }

    /** The thread that opened the session. */
    public String thread() {
        return thread;
    }

    /** The number of statements executed so far. */
    public int statementCount() {
        return statements.get();
    }

    int nextStatement() {
        return statements.incrementAndGet();
    }

    @Override
    public String toString() {
        return "QlSession#" + id + "[tx=" + transaction + ", connection=" + connection + ", thread=" + thread + "]";
    }
}
