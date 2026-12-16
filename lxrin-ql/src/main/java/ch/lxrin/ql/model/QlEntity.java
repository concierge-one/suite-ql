package ch.lxrin.ql.model;

import ch.lxrin.ql.query.SqlBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A table with an alias in a query. Generated subclasses such as {@code Uc_} add a typed field per column
 * ({@code uc.name}) and a method per relation ({@code uc.joinUcText()}):
 *
 * <pre>{@code
 * Uc_ uc = new Uc_("u");   // uc u
 * }</pre>
 *
 * @param <E> the definition interface
 */
public abstract class QlEntity<E> {

    private final EntityModel<E> model;
    private final String alias;
    private final List<QlColumn<?>> columns;

    /** Used by generated code. */
    protected QlEntity(EntityModel<E> model, String alias) {
        this.model = model;
        this.alias = SqlBuilder.requireIdentifier(alias, "alias");
        List<QlColumn<?>> list = new ArrayList<>(model.columns().size());
        for (ColumnModel<?> c : model.columns()) {
            list.add(new QlColumn<>(this, c));
        }
        this.columns = Collections.unmodifiableList(list);
    }

    /** The alias, e.g. {@code u}. */
    public String getAlias() {
        return alias;
    }

    /** The entity's metadata. */
    public EntityModel<E> getModel() {
        return model;
    }

    /** All columns in declaration order. */
    public List<QlColumn<?>> columns() {
        return columns;
    }

    /** The column at the given index; used by generated code. */
    @SuppressWarnings("unchecked")
    protected final <T> QlColumn<T> column(int index) {
        return (QlColumn<T>) columns.get(index);
    }

    /** The column with the given native name. */
    public QlColumn<?> column(String nativeName) {
        ColumnModel<?> c = model.column(nativeName)
                .orElseThrow(() -> new IllegalArgumentException("No column " + nativeName + " in " + model.table()));
        return columns.get(c.index());
    }

    /** The relation at the given index; used by generated code. */
    @SuppressWarnings("unchecked")
    protected final <T extends QlEntity<?>> Relation<T> relation(int index) {
        return (Relation<T>) new Relation<>(this, model.relations().get(index));
    }

    /** Renders {@code table alias}. */
    public void appendTableTo(SqlBuilder sql) {
        sql.appendTable(model.schema(), model.table()).append(' ').appendIdentifier(alias);
    }

    @Override
    public String toString() {
        return model.table() + " " + alias;
    }
}
