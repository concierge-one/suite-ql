package ch.lxrin.ql.query;

import java.util.function.Consumer;

/**
 * A computed field such as {@code count(*)} or {@code lower(u.name)}.
 *
 * @param <T> the Java type of the result
 */
public final class Expression<T> implements Field<T> {

    private final Class<T> type;
    private final Consumer<SqlBuilder> renderer;

    /** Creates an expression of the given type rendered by the given function. */
    public Expression(Class<T> type, Consumer<SqlBuilder> renderer) {
        this.type = type;
        this.renderer = renderer;
    }

    @Override
    public Class<T> type() {
        return type;
    }

    @Override
    public void appendTo(SqlBuilder sql) {
        renderer.accept(sql);
    }
}
