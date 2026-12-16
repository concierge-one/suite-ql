package ch.lxrin.ql.runtime;

import java.util.List;

/**
 * A statement executed by LxrinQL, passed to the {@link IQlDebugListener}s.
 *
 * @param session  the session
 * @param number   the statement's number within the session
 * @param kind     {@code select}, {@code selectInto}, {@code update}, {@code delete}, {@code insert}, {@code nextval}, ...
 * @param sql      the SQL with {@code ?} placeholders
 * @param binds    the bind values
 * @param millis   the execution time, -1 before execution
 * @param rows     the number of read or changed rows, -1 if unknown
 * @param error    the error, or {@code null}
 */
public record QlStatementEvent(QlSession session, int number, String kind, String sql, List<Object> binds, long millis, long rows,
                               Throwable error) {

    /** The SQL with the bind values written in, for reading and copying into a SQL console. */
    public String inlinedSql() {
        return SqlLog.inline(sql, binds);
    }
}
