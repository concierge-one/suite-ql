package ch.lxrin.ql.query;

import ch.lxrin.ql.entity.Listeners;
import ch.lxrin.ql.entity.QlEntityListener;
import ch.lxrin.ql.model.QlEntity;
import ch.lxrin.ql.runtime.QlExecutor;

import java.util.ArrayList;
import java.util.List;

/**
 * A {@code DELETE}, created by {@code QL.createDelete(uc, (c, b) -> c.where(..))}. A {@code DELETE} without
 * {@code where(..)} is refused unless {@link #all()} is called. The entity's {@link QlEntityListener} runs before
 * and after.
 *
 * @param <E> the definition interface of the table
 */
public final class Delete<E> {

    private final QlEntity<E> table;
    private final Binds binds;
    private final List<QlEntity<?>> using = new ArrayList<>();
    private final List<Condition> where = new ArrayList<>();
    private boolean all;

    /** Use {@code QL.createDelete(..)}. */
    public Delete(QlEntity<E> table, Binds binds) {
        this.table = table;
        this.binds = binds == null ? new Binds() : binds;
    }

    /** {@code DELETE .. USING other}: other tables for the {@code WHERE} condition. */
    public Delete<E> using(QlEntity<?> other) {
        using.add(other);
        return this;
    }

    /** Adds a {@code WHERE} condition; several calls are joined with {@code AND}. */
    public Delete<E> where(Condition condition) {
        where.add(condition);
        return this;
    }

    /** Allows a {@code DELETE} without {@code WHERE}: every row is deleted. */
    public Delete<E> all() {
        all = true;
        return this;
    }

    /** The table. */
    public QlEntity<E> table() {
        return table;
    }

    /** The binds. */
    public Binds binds() {
        return binds;
    }

    /** Runs the listener and the {@code DELETE}; returns the number of deleted rows. */
    public int execute() {
        QlEntityListener<E> listener = Listeners.of(table.getModel());
        listener.beforeDeleteStatement(this);
        int rows = QlExecutor.update(render(), "delete");
        listener.afterDeleteStatement(this, rows);
        return rows;
    }

    /** The SQL and binds. */
    public RenderedSql render() {
        Condition w = Condition.all(where);
        if (w == Condition.NONE && !all) {
            throw new IllegalStateException("DELETE FROM " + table.getModel().table() + " without where(..); call all() to delete every row");
        }
        SqlBuilder sql = new SqlBuilder().append("DELETE FROM ");
        table.appendTableTo(sql);
        for (int i = 0; i < using.size(); i++) {
            sql.append(i == 0 ? " USING " : ", ");
            using.get(i).appendTableTo(sql);
        }
        if (w != Condition.NONE) {
            sql.append(" WHERE ").append(w);
        }
        return sql.toSql();
    }

    @Override
    public String toString() {
        return render().sql();
    }
}
