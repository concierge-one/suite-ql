package ch.lxrin.ql.query;

/**
 * A list bind value, sent as one PostgreSQL array: {@code u.uc_nr = ANY(?)}.
 *
 * @param elementType the Java type of the elements
 * @param elements    the elements
 */
public record SqlArray(Class<?> elementType, Object[] elements) {
}
