package ch.lxrin.ql.runtime;

import java.sql.Connection;
import java.util.List;

/**
 * Where LxrinQL gets its connection, settings and beans from. In a Scout application this is
 * {@link ScoutQlContext}: the connection of the current Scout transaction. Tests without a Scout platform use
 * {@link JdbcQlContext}.
 */
public interface QlContext {

    /** The connection of the current transaction; not to be closed by the caller. */
    Connection connection();

    /** Logging and debugging settings. */
    QlSettings settings();

    /** The debug listeners, called when {@link QlSettings#debug()} is on. */
    List<IQlDebugListener> debugListeners();

    /** The session of the current transaction, for debugging; opened on first use. */
    QlSession session();

    /** An instance of a listener or repository: the Scout bean if there is one, otherwise a new instance. */
    <T> T instance(Class<T> type);
}
