package ch.lxrin.ql.query;

import java.util.List;

/**
 * SQL with its bind values, ready for a {@code PreparedStatement}.
 *
 * @param sql    the SQL with {@code ?} placeholders
 * @param values the bind values; {@link SqlArray} for lists
 * @param types  the Java type of every bind value, used for {@code NULL}s
 */
public record RenderedSql(String sql, List<Object> values, List<Class<?>> types) {
}
