package ch.lxrin.ql.runtime;

/**
 * How LxrinQL logs and traces. In Scout, read from {@code config.properties} (see {@link QlConfigProperties}).
 *
 * @param logSql          log every statement (logger {@code ch.lxrin.ql.sql}, level INFO)
 * @param logBinds        write the bind values into the logged SQL
 * @param slowQueryMillis log statements that take longer as WARN; 0 turns it off
 * @param debug           trace sessions and statements (logger {@code ch.lxrin.ql.debug}) and call the {@link IQlDebugListener}s
 */
public record QlSettings(boolean logSql, boolean logBinds, long slowQueryMillis, boolean debug) {

    /** Nothing is logged. */
    public static final QlSettings SILENT = new QlSettings(false, true, 0, false);
}
