package ch.lxrin.ql.model;

/**
 * A relation of an entity in a query, e.g. {@code uc.joinUcText()}. Joined with
 * {@code .joinImplicit(uc.joinUcText(), ucText.getAlias())}: the {@code ON} condition comes from the annotation.
 *
 * @param <T> the query model of the target, e.g. {@code UcText_}
 */
public final class Relation<T extends QlEntity<?>> {

    private final QlEntity<?> source;
    private final RelationModel model;

    Relation(QlEntity<?> source, RelationModel model) {
        this.source = source;
        this.model = model;
    }

    /** The entity the relation starts from. */
    public QlEntity<?> source() {
        return source;
    }

    /** The relation's metadata. */
    public RelationModel model() {
        return model;
    }

    /** Creates the target's query model with the given alias. */
    @SuppressWarnings("unchecked")
    public T target(String alias) {
        return (T) model.targetModel().alias(alias);
    }

    @Override
    public String toString() {
        return source.getAlias() + "." + model.name() + "()";
    }
}
