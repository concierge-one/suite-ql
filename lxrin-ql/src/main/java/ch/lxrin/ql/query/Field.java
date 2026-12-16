package ch.lxrin.ql.query;

/**
 * Something with a value in SQL: a column ({@code uc.name}), a bind ({@code b.setLong(5L)}) or an expression
 * ({@code count()}, {@code lower(uc.name)}).
 *
 * @param <T> the Java type of the value
 */
public interface Field<T> {

    /** The Java type of the value. */
    Class<T> type();

    /** Renders the field. Internal. */
    void appendTo(SqlBuilder sql);

    /** {@code field ASC}. */
    default SortField asc() {
        return new SortField(this, true);
    }

    /** {@code field DESC}. */
    default SortField desc() {
        return new SortField(this, false);
    }
}
