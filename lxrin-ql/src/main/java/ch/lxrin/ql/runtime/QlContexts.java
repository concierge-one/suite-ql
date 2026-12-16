package ch.lxrin.ql.runtime;

/**
 * Holds the {@link QlContext} statements run on: {@link ScoutQlContext} unless another one was installed, e.g. a
 * {@link JdbcQlContext} in tests.
 */
public final class QlContexts {

    private static final QlContext SCOUT = new ScoutQlContext();
    private static final ThreadLocal<QlContext> LOCAL = new ThreadLocal<>();
    private static volatile QlContext global;

    private QlContexts() {}

    /** The context of the current thread. */
    public static QlContext current() {
        QlContext local = LOCAL.get();
        if (local != null) {
            return local;
        }
        QlContext g = global;
        return g != null ? g : SCOUT;
    }

    /** Uses the context for all threads; {@code null} returns to Scout. */
    public static void setGlobal(QlContext context) {
        global = context;
    }

    /** Runs the action with the context on this thread. */
    public static void runWith(QlContext context, Runnable action) {
        QlContext before = LOCAL.get();
        LOCAL.set(context);
        try {
            action.run();
        }
        finally {
            if (before == null) {
                LOCAL.remove();
            }
            else {
                LOCAL.set(before);
            }
        }
    }
}
