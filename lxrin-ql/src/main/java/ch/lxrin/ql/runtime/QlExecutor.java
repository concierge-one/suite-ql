package ch.lxrin.ql.runtime;

import ch.lxrin.ql.query.RenderedSql;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Runs SQL on the connection of the current {@link QlContext}, binds the values, logs and calls the debug
 * listeners. Internal: statements and repositories call it.
 */
public final class QlExecutor {

    private static final Logger SQL_LOG = LoggerFactory.getLogger("ch.lxrin.ql.sql");
    private static final Logger DEBUG_LOG = LoggerFactory.getLogger("ch.lxrin.ql.debug");

    private QlExecutor() {}

    /**
     * Reads a result set.
     *
     * @param <R> the result
     */
    @FunctionalInterface
    public interface ResultHandler<R> {
        /** Reads the rows. */
        R handle(ResultSet rs) throws SQLException;
    }

    @FunctionalInterface
    private interface Work<R> {
        R run(PreparedStatement ps, long[] rows, boolean track) throws SQLException;
    }

    /** Runs a query. {@code maxRows} and {@code fetchSize} of 0 mean the driver's default. */
    public static <R> R query(RenderedSql sql, String kind, int maxRows, int fetchSize, ResultHandler<R> handler) {
        return execute(sql.sql(), List.of(sql), kind, (ps, rows, track) -> {
            if (maxRows > 0) {
                ps.setMaxRows(maxRows);
            }
            if (fetchSize > 0) {
                ps.setFetchSize(fetchSize);
            }
            try (ResultSet rs = ps.executeQuery()) {
                R result = handler.handle(track ? counting(rs, rows) : rs);
                if (result instanceof Collection<?> c) {
                    rows[0] = c.size();
                }
                return result;
            }
        });
    }

    /** Runs an {@code INSERT}/{@code UPDATE}/{@code DELETE}; returns the number of changed rows. */
    public static int update(RenderedSql sql, String kind) {
        return execute(sql.sql(), List.of(sql), kind, (ps, rows, track) -> {
            int n = ps.executeUpdate();
            rows[0] = n;
            return n;
        });
    }

    /** Runs the same statement for every bind set as one JDBC batch; returns the changed rows per bind set. */
    public static int[] batch(List<RenderedSql> statements, String kind) {
        if (statements.isEmpty()) {
            return new int[0];
        }
        String sql = statements.getFirst().sql();
        return execute(sql, statements, kind, (ps, rows, track) -> {
            Connection connection = ps.getConnection();
            for (RenderedSql s : statements) {
                bindAll(connection, ps, s);
                ps.addBatch();
            }
            int[] result = ps.executeBatch();
            long total = 0;
            for (int n : result) {
                total += Math.max(n, 0);
            }
            rows[0] = total;
            return result;
        });
    }

    private static <R> R execute(String sql, List<RenderedSql> binds, String kind, Work<R> work) {
        QlContext context = QlContexts.current();
        QlSettings settings = context.settings();
        QlSession session = settings.debug() ? context.session() : null;
        List<Object> firstBinds = binds.getFirst().values();
        int number = session != null ? session.nextStatement() : 0;
        if (session != null) {
            QlStatementEvent before = new QlStatementEvent(session, number, kind, sql, firstBinds, -1, -1, null);
            for (IQlDebugListener l : context.debugListeners()) {
                l.beforeStatement(before);
            }
        }
        boolean track = settings.logSql() || settings.slowQueryMillis() > 0 || session != null;
        long[] rows = {-1};
        long start = System.nanoTime();
        Throwable error = null;
        try {
            Connection connection = context.connection();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                if (binds.size() == 1) {
                    bindAll(connection, ps, binds.getFirst());
                }
                return work.run(ps, rows, track);
            }
        }
        catch (SQLException e) {
            QlException ex = new QlException("{} failed: {} [SQL state {}]\nSQL: {}", kind, e.getMessage(), e.getSQLState(), sql, e);
            error = ex;
            throw ex;
        }
        catch (RuntimeException | Error e) {
            error = e;
            throw e;
        }
        finally {
            long millis = (System.nanoTime() - start) / 1_000_000;
            log(settings, session, number, kind, sql, firstBinds, binds.size(), millis, rows[0], error);
            if (session != null) {
                QlStatementEvent after = new QlStatementEvent(session, number, kind, sql, firstBinds, millis, rows[0], error);
                for (IQlDebugListener l : context.debugListeners()) {
                    l.afterStatement(after);
                }
            }
        }
    }

    private static void bindAll(Connection connection, PreparedStatement ps, RenderedSql sql) throws SQLException {
        List<Object> values = sql.values();
        List<Class<?>> types = sql.types();
        for (int i = 0; i < values.size(); i++) {
            Values.bind(connection, ps, i + 1, values.get(i), types.get(i));
        }
    }

    private static void log(QlSettings settings, QlSession session, int number, String kind, String sql, List<Object> binds,
                            int batchSize, long millis, long rows, Throwable error) {
        boolean slow = settings.slowQueryMillis() > 0 && millis >= settings.slowQueryMillis();
        if (!settings.logSql() && !slow && session == null) {
            return;
        }
        String text = settings.logBinds() ? SqlLog.inline(sql, binds) : sql;
        String batch = batchSize > 1 ? ", batch of " + batchSize : "";
        String rowText = rows >= 0 ? rows + " row" + (rows == 1 ? "" : "s") : "-";
        if (slow) {
            SQL_LOG.warn("Slow {} ({} ms, {}{}): {}", kind, millis, rowText, batch, text);
        }
        else if (settings.logSql() && session == null) { // with debug on, the debug log below carries the statement
            if (error != null) {
                SQL_LOG.info("{} failed ({} ms{}): {}", kind, millis, batch, text);
            }
            else {
                SQL_LOG.info("{} ({} ms, {}{}): {}", kind, millis, rowText, batch, text);
            }
        }
        if (session != null) {
            DEBUG_LOG.info("session #{} statement #{} {} {} ms, {}{}{}: {}", session.id(), number, kind, millis, rowText, batch,
                    error != null ? ", FAILED: " + error.getMessage() : "", text);
        }
    }

    static void notifySessionOpened(QlContext context, QlSession session) {
        DEBUG_LOG.info("session #{} opened: transaction {}, connection {}, thread {}", session.id(), session.transaction(),
                session.connection(), session.thread());
        for (IQlDebugListener l : context.debugListeners()) {
            l.sessionOpened(session);
        }
    }

    static void notifySessionEnd(QlContext context, QlSession session, BiConsumer<IQlDebugListener, QlSession> event, String what) {
        DEBUG_LOG.info("session #{} {} after {} statements", session.id(), what, session.statementCount());
        for (IQlDebugListener l : context.debugListeners()) {
            event.accept(l, session);
        }
    }

    /** Counts the rows read through {@code next()} for the log. */
    private static ResultSet counting(ResultSet rs, long[] rows) {
        rows[0] = 0;
        return (ResultSet) Proxy.newProxyInstance(QlExecutor.class.getClassLoader(), new Class<?>[]{ResultSet.class}, (proxy, method, args) -> {
            try {
                Object result = method.invoke(rs, args);
                if (method.getName().equals("next") && Boolean.TRUE.equals(result)) {
                    rows[0]++;
                }
                return result;
            }
            catch (java.lang.reflect.InvocationTargetException e) {
                throw e.getCause();
            }
        });
    }
}
