package ch.lxrin.ql.query;

/**
 * A bind value: rendered as {@code ?}, sent as JDBC parameter. Created by {@link Binds}.
 *
 * @param <T> the Java type
 */
public final class Param<T> implements Field<T> {

    private final T value;
    private final Class<T> type;

    Param(T value, Class<T> type) {
        this.value = value;
        this.type = type;
    }

    /** The value; {@code null} renders {@code NULL} and turns {@code eq}/{@code ne} into {@code IS [NOT] NULL}. */
    public T value() {
        return value;
    }

    @Override
    public Class<T> type() {
        return type;
    }

    @Override
    public void appendTo(SqlBuilder sql) {
        sql.appendBind(value, type);
    }

    @Override
    public String toString() {
        return "?=" + value;
    }
}
