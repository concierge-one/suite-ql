package ch.lxrin.ql.model;

/**
 * The metadata of a column, read from {@code @Column}, {@code @Id} and {@code @Sequence}.
 *
 * @param index      position of the column in its entity
 * @param property   the method name, e.g. {@code ucNr}
 * @param nativeName the column name in the database, e.g. {@code uc_nr}
 * @param javaType   the Java type, e.g. {@code Long.class}
 * @param notNull    {@code NOT NULL}
 * @param length     maximum length of a string, 0 for unlimited
 * @param id         whether this is the main column (primary key)
 * @param insertable written by repository inserts
 * @param updatable  written by repository updates
 * @param unique     the values are unique ({@code @Column(unique = true)}); enforced by the database, not checked by LxrinQL
 * @param <T>        the Java type
 */
public record ColumnModel<T>(int index, String property, String nativeName, Class<T> javaType, boolean notNull, int length,
                             boolean id, boolean insertable, boolean updatable, boolean unique) {
}
