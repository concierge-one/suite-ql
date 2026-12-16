package ch.lxrin.ql.runtime;

import java.lang.reflect.InvocationTargetException;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

/**
 * A {@link QlContext} on a plain JDBC connection, for tests and tools without a Scout platform:
 *
 * <pre>{@code
 * QlContexts.runWith(new JdbcQlContext(connection), () -> { ... });
 * }</pre>
 *
 * <p>Transactions are the caller's business ({@code connection.commit()}).</p>
 */
public class JdbcQlContext implements QlContext {

    private final Connection connection;
    private QlSettings settings = QlSettings.SILENT;
    private final List<IQlDebugListener> listeners = new ArrayList<>();
    private QlSession session;

    /** Uses the given connection. */
    public JdbcQlContext(Connection connection) {
        this.connection = connection;
    }

    /** Sets the logging and debugging settings. */
    public JdbcQlContext withSettings(QlSettings settings) {
        this.settings = settings;
        return this;
    }

    /** Adds a debug listener. */
    public JdbcQlContext withDebugListener(IQlDebugListener listener) {
        listeners.add(listener);
        return this;
    }

    @Override
    public Connection connection() {
        return connection;
    }

    @Override
    public QlSettings settings() {
        return settings;
    }

    @Override
    public List<IQlDebugListener> debugListeners() {
        return listeners;
    }

    @Override
    public synchronized QlSession session() {
        if (session == null) {
            session = new QlSession("jdbc", connection.toString());
            QlExecutor.notifySessionOpened(this, session);
        }
        return session;
    }

    @Override
    public <T> T instance(Class<T> type) {
        try {
            var constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        }
        catch (NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new QlException("Cannot create {}", type.getName(), e);
        }
    }
}
