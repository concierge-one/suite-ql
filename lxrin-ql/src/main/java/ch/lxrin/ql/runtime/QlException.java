package ch.lxrin.ql.runtime;

import org.eclipse.scout.rt.platform.exception.ProcessingException;

import java.sql.SQLException;

/**
 * An error of LxrinQL or the database. A Scout {@link ProcessingException}, so the Scout job and service
 * infrastructure handles it like any other processing error.
 */
public class QlException extends ProcessingException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception; the message may contain SLF4J placeholders {@code {}} and a {@link Throwable} as last
     * argument becomes the cause.
     */
    public QlException(String message, Object... args) {
        super(message, args);
    }

    /** The SQL state of the database error, or {@code null}. */
    public String getSqlState() {
        for (Throwable t = getCause(); t != null; t = t.getCause()) {
            if (t instanceof SQLException e && e.getSQLState() != null) {
                return e.getSQLState();
            }
        }
        return null;
    }

    /** Whether the error is a unique constraint violation (SQL state 23505). */
    public boolean isUniqueViolation() {
        return "23505".equals(getSqlState());
    }

    /** Whether the error is a foreign key violation (SQL state 23503). */
    public boolean isForeignKeyViolation() {
        return "23503".equals(getSqlState());
    }
}
