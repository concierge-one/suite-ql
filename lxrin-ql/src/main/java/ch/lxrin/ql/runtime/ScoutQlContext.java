package ch.lxrin.ql.runtime;

import org.eclipse.scout.rt.platform.BEANS;
import org.eclipse.scout.rt.platform.config.CONFIG;
import org.eclipse.scout.rt.platform.transaction.AbstractTransactionMember;
import org.eclipse.scout.rt.platform.transaction.ITransaction;
import org.eclipse.scout.rt.platform.util.StringUtility;
import org.eclipse.scout.rt.server.jdbc.ISqlService;

import java.lang.reflect.InvocationTargetException;
import java.sql.Connection;
import java.util.List;

/**
 * Runs LxrinQL inside Eclipse Scout: the connection is the one the {@link ISqlService} registered in the current
 * {@link ITransaction}, so LxrinQL statements commit and roll back together with Scout's own SQL. Without a
 * Scout transaction (e.g. outside a {@code ServerRunContext}) statements fail.
 */
public class ScoutQlContext implements QlContext {

    private static final String SESSION_MEMBER_ID = "ch.lxrin.ql.session";

    @Override
    public Connection connection() {
        requireTransaction();
        return sqlService().getConnection();
    }

    /** The SQL service: {@code lxrin.ql.sqlService} or the {@link ISqlService} bean. */
    protected ISqlService sqlService() {
        String name = CONFIG.getPropertyValue(QlConfigProperties.SqlServiceProperty.class);
        if (StringUtility.isNullOrEmpty(name)) {
            return BEANS.get(ISqlService.class);
        }
        try {
            Class<?> type = Class.forName(name, true, Thread.currentThread().getContextClassLoader());
            return (ISqlService) BEANS.get(type);
        }
        catch (ClassNotFoundException e) {
            throw new QlException("lxrin.ql.sqlService: class {} not found", name, e);
        }
    }

    @Override
    public QlSettings settings() {
        return new QlSettings(
                CONFIG.getPropertyValue(QlConfigProperties.LogSqlProperty.class),
                CONFIG.getPropertyValue(QlConfigProperties.LogBindsProperty.class),
                CONFIG.getPropertyValue(QlConfigProperties.SlowQueryMillisProperty.class),
                CONFIG.getPropertyValue(QlConfigProperties.DebugProperty.class));
    }

    @Override
    public List<IQlDebugListener> debugListeners() {
        return BEANS.all(IQlDebugListener.class);
    }

    @Override
    public QlSession session() {
        ITransaction tx = requireTransaction();
        SessionMember member = (SessionMember) tx.getMember(SESSION_MEMBER_ID);
        if (member == null) {
            Connection connection = connection();
            member = new SessionMember(new QlSession(tx.toString(), connection.toString()), this);
            tx.registerMember(member);
            QlExecutor.notifySessionOpened(this, member.session);
        }
        return member.session;
    }

    @Override
    public <T> T instance(Class<T> type) {
        T bean = BEANS.opt(type);
        if (bean != null) {
            return bean;
        }
        try {
            var constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        }
        catch (NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new QlException("Cannot create {}: register it as Scout bean or give it a constructor without parameters",
                    type.getName(), e);
        }
    }

    private static ITransaction requireTransaction() {
        ITransaction tx = ITransaction.CURRENT.get();
        if (tx == null) {
            throw new QlException("No Scout transaction: run LxrinQL statements in a ServerRunContext or another RunContext "
                    + "with a transaction");
        }
        return tx;
    }

    /** Tracks the end of the Scout transaction for the debug listeners. */
    private static final class SessionMember extends AbstractTransactionMember {
        private final QlSession session;
        private final QlContext context;

        SessionMember(QlSession session, QlContext context) {
            super(SESSION_MEMBER_ID);
            this.session = session;
            this.context = context;
        }

        @Override
        public boolean needsCommit() {
            return true;
        }

        @Override
        public void commitPhase2() {
            QlExecutor.notifySessionEnd(context, session, IQlDebugListener::sessionCommitted, "committed");
        }

        @Override
        public void rollback() {
            QlExecutor.notifySessionEnd(context, session, IQlDebugListener::sessionRolledBack, "rolled back");
        }

        @Override
        public void release() {
            QlExecutor.notifySessionEnd(context, session, IQlDebugListener::sessionClosed, "closed");
        }
    }
}
