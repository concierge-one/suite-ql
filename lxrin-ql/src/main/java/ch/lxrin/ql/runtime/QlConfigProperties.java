package ch.lxrin.ql.runtime;

import org.eclipse.scout.rt.platform.config.AbstractBooleanConfigProperty;
import org.eclipse.scout.rt.platform.config.AbstractLongConfigProperty;
import org.eclipse.scout.rt.platform.config.AbstractStringConfigProperty;

/**
 * The Scout config properties of LxrinQL ({@code config.properties}):
 *
 * <pre>
 * # print every statement with its bind values (logger ch.lxrin.ql.sql)
 * lxrin.ql.log.sql=true
 * # log statements slower than 500 ms as WARN, also when lxrin.ql.log.sql is off
 * lxrin.ql.log.slowQueryMillis=500
 * # trace sessions (transaction, connection, commit/rollback) and statements (logger ch.lxrin.ql.debug)
 * # and call every IQlDebugListener bean
 * lxrin.ql.debug=true
 * </pre>
 */
public final class QlConfigProperties {

    private QlConfigProperties() {}

    /** {@code lxrin.ql.log.sql}: log every statement. */
    public static class LogSqlProperty extends AbstractBooleanConfigProperty {
        @Override
        public String getKey() {
            return "lxrin.ql.log.sql";
        }

        @Override
        public String description() {
            return "Logs every LxrinQL statement with its bind values (logger 'ch.lxrin.ql.sql', level INFO). Default: false.";
        }

        @Override
        public Boolean getDefaultValue() {
            return false;
        }
    }

    /** {@code lxrin.ql.log.binds}: write the bind values into logged SQL. */
    public static class LogBindsProperty extends AbstractBooleanConfigProperty {
        @Override
        public String getKey() {
            return "lxrin.ql.log.binds";
        }

        @Override
        public String description() {
            return "Writes the bind values into the logged SQL; false logs '?' placeholders, e.g. for sensitive data. Default: true.";
        }

        @Override
        public Boolean getDefaultValue() {
            return true;
        }
    }

    /** {@code lxrin.ql.log.slowQueryMillis}: threshold for slow statement warnings. */
    public static class SlowQueryMillisProperty extends AbstractLongConfigProperty {
        @Override
        public String getKey() {
            return "lxrin.ql.log.slowQueryMillis";
        }

        @Override
        public String description() {
            return "Statements that take longer are logged as WARN (logger 'ch.lxrin.ql.sql'). 0 turns it off. Default: 0.";
        }

        @Override
        public Long getDefaultValue() {
            return 0L;
        }
    }

    /** {@code lxrin.ql.debug}: trace sessions and statements. */
    public static class DebugProperty extends AbstractBooleanConfigProperty {
        @Override
        public String getKey() {
            return "lxrin.ql.debug";
        }

        @Override
        public String description() {
            return "Traces every session (Scout transaction, connection, commit, rollback) and statement with timing "
                    + "(logger 'ch.lxrin.ql.debug') and calls all IQlDebugListener beans. Default: false.";
        }

        @Override
        public Boolean getDefaultValue() {
            return false;
        }
    }

    /** {@code lxrin.ql.sqlService}: the Scout SQL service whose connection is used. */
    public static class SqlServiceProperty extends AbstractStringConfigProperty {
        @Override
        public String getKey() {
            return "lxrin.ql.sqlService";
        }

        @Override
        public String description() {
            return "Fully qualified class name of the Scout ISqlService whose transaction connection LxrinQL uses. "
                    + "Default: the ISqlService bean.";
        }
    }
}
