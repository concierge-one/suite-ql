package ch.lxrin.ql.model;

import ch.lxrin.ql.query.Field;
import ch.lxrin.ql.query.SqlBuilder;

/**
 * A column of a {@link QlEntity}, e.g. {@code uc.name}; renders as {@code u.name}.
 *
 * @param <T> the Java type
 */
public final class QlColumn<T> implements Field<T> {

    private final QlEntity<?> entity;
    private final ColumnModel<T> model;

    QlColumn(QlEntity<?> entity, ColumnModel<T> model) {
        this.entity = entity;
        this.model = model;
    }

    /** The table this column belongs to. */
    public QlEntity<?> entity() {
        return entity;
    }

    /** The column's metadata. */
    public ColumnModel<T> model() {
        return model;
    }

    /** The native column name. */
    public String nativeName() {
        return model.nativeName();
    }

    @Override
    public Class<T> type() {
        return model.javaType();
    }

    @Override
    public void appendTo(SqlBuilder sql) {
        sql.appendColumn(entity, model.nativeName());
    }

    @Override
    public String toString() {
        return entity.getAlias() + "." + model.nativeName();
    }
}
