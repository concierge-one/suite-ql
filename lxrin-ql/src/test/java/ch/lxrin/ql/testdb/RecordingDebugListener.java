package ch.lxrin.ql.testdb;

import ch.lxrin.ql.runtime.IQlDebugListener;
import ch.lxrin.ql.runtime.QlSession;
import ch.lxrin.ql.runtime.QlStatementEvent;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** A debug listener as an application would write it; a Scout bean through IQlDebugListener. */
public class RecordingDebugListener implements IQlDebugListener {

    public static final List<String> EVENTS = new CopyOnWriteArrayList<>();

    @Override
    public void sessionOpened(QlSession session) {
        EVENTS.add("opened #" + session.id());
    }

    @Override
    public void afterStatement(QlStatementEvent event) {
        EVENTS.add(event.kind() + " #" + event.session().id() + ": " + event.inlinedSql());
    }

    @Override
    public void sessionCommitted(QlSession session) {
        EVENTS.add("committed #" + session.id());
    }

    @Override
    public void sessionRolledBack(QlSession session) {
        EVENTS.add("rolled back #" + session.id());
    }
}
