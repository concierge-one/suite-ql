package ch.lxrin.ql.query;

import java.util.List;

/**
 * A list of bind values for {@code in(..)}: sent as one PostgreSQL array, {@code u.uc_nr = ANY(?)}. The SQL is
 * the same for every list size, so PostgreSQL can reuse the statement plan.
 *
 * @param <T> the element type
 */
public final class BindList<T> {

    private final List<T> values;
    private final Class<T> type;

    BindList(List<T> values, Class<T> type) {
        this.values = values;
        this.type = type;
    }

    /** The values. */
    public List<T> values() {
        return values;
    }

    /** The element type. */
    public Class<T> type() {
        return type;
    }

    void appendTo(SqlBuilder sql) {
        sql.appendBind(new SqlArray(type, values.toArray()), SqlArray.class);
    }
}
