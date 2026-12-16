package ch.lxrin.ql.query;

import ch.lxrin.ql.entity.Listeners;
import ch.lxrin.ql.entity.QlEntityListener;
import ch.lxrin.ql.model.QlColumn;
import ch.lxrin.ql.model.QlEntity;
import ch.lxrin.ql.runtime.QlExecutor;

import java.util.ArrayList;
import java.util.List;

/**
 * An {@code UPDATE}, created by {@code QL.createUpdate(uc, (c, b) -> ..)}:
 *
 * <pre>{@code
 * int rows = QL.createUpdate(uc, (c, b) -> c
 *         .set(uc.name, b.setString("Neu"))
 *         .where(eq(uc.ucNr, b.setLong(nr))))
 *         .execute();
 * }</pre>
 *
 * <p>An {@code UPDATE} without {@code where(..)} is refused unless {@link #all()} is called. The entity's
 * {@link QlEntityListener} runs before and after. A {@code @Version} column is incremented
 * ({@code version = version + 1}) unless the statement sets it.</p>
 *
 * @param <E> the definition interface of the table
 */
public final class Update<E> {

    private record Assignment(QlColumn<?> column, Field<?> value) {
    }

    private final QlEntity<E> table;
    private final Binds binds;
    private final List<Assignment> assignments = new ArrayList<>();
    private final List<QlEntity<?>> from = new ArrayList<>();
    private final List<Condition> where = new ArrayList<>();
    private boolean all;

    /** Use {@code QL.createUpdate(..)}. */
    public Update(QlEntity<E> table, Binds binds) {
        this.table = table;
        this.binds = binds == null ? new Binds() : binds;
    }

    /** {@code SET column = value}: {@code set(uc.name, b.setString("x"))} or {@code set(uc.count, plus(uc.count, 1))}. */
    public <T> Update<E> set(QlColumn<T> column, Field<? extends T> value) {
        if (column.entity() != table) {
            throw new IllegalArgumentException(column + " is not a column of " + table);
        }
        assignments.removeIf(a -> a.column().nativeName().equals(column.nativeName()));
        assignments.add(new Assignment(column, value));
        return this;
    }

    /** {@code SET column = ?} with the given value. */
    public <T> Update<E> set(QlColumn<T> column, T value) {
        return set(column, binds.set(value, column.type()));
    }

    /** {@code SET column = NULL}. */
    public <T> Update<E> setNull(QlColumn<T> column) {
        T value = null;
        return set(column, binds.set(value, column.type()));
    }

    /** Whether a {@code SET} for the column exists; useful in listeners. */
    public boolean isSet(QlColumn<?> column) {
        return assignments.stream().anyMatch(a -> a.column().nativeName().equals(column.nativeName()));
    }

    /** {@code UPDATE .. FROM other}: other tables for the {@code WHERE} condition. */
    public Update<E> from(QlEntity<?> other) {
        from.add(other);
        return this;
    }

    /** Adds a {@code WHERE} condition; several calls are joined with {@code AND}. */
    public Update<E> where(Condition condition) {
        where.add(condition);
        return this;
    }

    /** Allows an {@code UPDATE} without {@code WHERE}: every row is changed. */
    public Update<E> all() {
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

    /** Runs the listener and the {@code UPDATE}; returns the number of changed rows. */
    public int execute() {
        QlEntityListener<E> listener = Listeners.of(table.getModel());
        listener.beforeUpdateStatement(this);
        int rows = QlExecutor.update(render(), "update");
        listener.afterUpdateStatement(this, rows);
        return rows;
    }

    /** The SQL and binds. */
    public RenderedSql render() {
        if (assignments.isEmpty()) {
            throw new IllegalStateException("UPDATE without set(..)");
        }
        Condition w = Condition.all(where);
        if (w == Condition.NONE && !all) {
            throw new IllegalStateException("UPDATE " + table.getModel().table() + " without where(..); call all() to update every row");
        }
        SqlBuilder sql = new SqlBuilder().append("UPDATE ");
        table.appendTableTo(sql);
        sql.append(" SET ");
        for (int i = 0; i < assignments.size(); i++) {
            Assignment a = assignments.get(i);
            if (i > 0) {
                sql.append(", ");
            }
            sql.unqualified(() -> a.column().appendTo(sql));
            sql.append(" = ").append(a.value());
        }
        table.getModel().version().ifPresent(v -> {
            if (assignments.stream().noneMatch(a -> a.column().nativeName().equals(v.nativeName()))) {
                // @Version: count the change, without checking it
                sql.append(", ").appendIdentifier(v.nativeName()).append(" = ").appendColumn(table, v.nativeName()).append(" + 1");
            }
        });
        for (int i = 0; i < from.size(); i++) {
            sql.append(i == 0 ? " FROM " : ", ");
            from.get(i).appendTableTo(sql);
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
