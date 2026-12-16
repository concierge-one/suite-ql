package ch.lxrin.ql.runtime;

import org.eclipse.scout.rt.platform.ApplicationScoped;

/**
 * Hooks into LxrinQL for debugging: which session is opened, what runs, how long it takes, how it ends. Every
 * implementation is a Scout bean and is called when {@code lxrin.ql.debug=true}:
 *
 * <pre>{@code
 * public class MyQlDebugListener implements IQlDebugListener {
 *     @Override
 *     public void afterStatement(QlStatementEvent event) {
 *         if (event.millis() > 100) {
 *             LOG.warn("slow: {}", event.inlinedSql());
 *         }
 *     }
 * }
 * }</pre>
 */
@ApplicationScoped
public interface IQlDebugListener {

    /** A session was opened: the first statement of a Scout transaction fetched its connection. */
    default void sessionOpened(QlSession session) {
    }

    /** A statement is about to run. */
    default void beforeStatement(QlStatementEvent event) {
    }

    /** A statement ran, successfully or not ({@link QlStatementEvent#error()}). */
    default void afterStatement(QlStatementEvent event) {
    }

    /** The session's transaction was committed. */
    default void sessionCommitted(QlSession session) {
    }

    /** The session's transaction was rolled back. */
    default void sessionRolledBack(QlSession session) {
    }

    /** The session ended and its connection was released. */
    default void sessionClosed(QlSession session) {
    }
}
