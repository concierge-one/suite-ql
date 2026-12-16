package ch.lxrin.ql.entity;

import ch.lxrin.ql.model.ColumnModel;
import ch.lxrin.ql.model.EntityModel;
import ch.lxrin.ql.model.RelationModel;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;

/**
 * The base of the generated entity implementations ({@code Uc_Entity implements Uc}): holds the column values,
 * remembers which were changed and loads relations on first access. Not used directly: entities come from
 * {@code repository.createEntity()}, {@code repository.findByKey(..)} or
 * {@code QL.createContribution(Uc.class, ..)}.
 *
 * @param <E> the definition interface
 */
public abstract class EntityObject<E> {

    private final EntityModel<E> model;
    private final Object[] values;
    private final BitSet changed;
    private final Object[] relations;
    private boolean persisted;
    private Object persistedKey;
    private Object persistedVersion;

    /** Used by generated code. */
    protected EntityObject(EntityModel<E> model) {
        this.model = model;
        this.values = new Object[model.columns().size()];
        this.changed = new BitSet(values.length);
        this.relations = new Object[model.relations().size()];
    }

    /** Creates an entity from a loaded row; used by queries. */
    @SuppressWarnings("unchecked")
    public static <E> E loaded(EntityModel<E> model, Object[] row) {
        EntityObject<E> e = model.newEntity();
        System.arraycopy(row, 0, e.values, 0, e.values.length);
        e.markPersisted();
        return (E) e;
    }

    /** The value of the column at the given index; used by generated getters. */
    @SuppressWarnings("unchecked")
    protected final <T> T qlGet(int index) {
        return (T) values[index];
    }

    /** Sets the value of the column at the given index; used by generated setters. */
    protected final void qlSet(int index, Object value) {
        values[index] = value;
        changed.set(index);
        Arrays.fill(relations, null);
    }

    /** The entity of a to-one relation, loaded on first access; used by generated code. */
    @SuppressWarnings("unchecked")
    protected final <T> T qlOne(int relation) {
        Object cached = relations[relation];
        if (cached == null) {
            cached = Entities.loadRelation(this, model.relations().get(relation));
            relations[relation] = cached == null ? NullRelation.INSTANCE : cached;
        }
        return cached == NullRelation.INSTANCE ? null : (T) cached;
    }

    /** The entities of a to-many relation, loaded on first access; used by generated code. */
    @SuppressWarnings("unchecked")
    protected final <T> List<T> qlMany(int relation) {
        Object cached = relations[relation];
        if (cached == null) {
            cached = Entities.loadRelation(this, model.relations().get(relation));
            relations[relation] = cached;
        }
        return (List<T>) cached;
    }

    // ---------------------------------------------------------------------------------------------------- internal

    EntityModel<E> qlModel() {
        return model;
    }

    Object[] qlValues() {
        return values;
    }

    BitSet qlChanged() {
        return changed;
    }

    boolean qlPersisted() {
        return persisted;
    }

    Object qlPersistedKey() {
        return persistedKey;
    }

    Object qlPersistedVersion() {
        return persistedVersion;
    }

    /** Sets a value without marking it changed. */
    void qlLoad(int index, Object value) {
        values[index] = value;
    }

    Object qlValue(RelationModel relation) {
        return model.column(relation.localColumn(model)).map(c -> values[c.index()]).orElse(null);
    }

    void markPersisted() {
        persisted = true;
        changed.clear();
        persistedKey = model.id().map(c -> values[c.index()]).orElse(null);
        persistedVersion = model.version().map(c -> values[c.index()]).orElse(null);
        Arrays.fill(relations, null);
    }

    void markDeleted() {
        persisted = false;
        persistedKey = null;
        persistedVersion = null;
        changed.set(0, values.length);
    }

    // ---------------------------------------------------------------------------------------------------- Object

    private Object key() {
        return model.id().map(c -> values[c.index()]).orElse(null);
    }

    /** Entities are equal when they have the same type and the same non-null key. */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof EntityObject<?> other) || other.model != model) {
            return false;
        }
        Object key = key();
        return key != null && key.equals(other.key());
    }

    @Override
    public int hashCode() {
        Object key = key();
        return key != null ? Objects.hash(model.type(), key) : System.identityHashCode(this);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(model.type().getSimpleName()).append('[');
        List<ColumnModel<?>> columns = model.columns();
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(columns.get(i).property()).append('=').append(values[i] instanceof byte[] b ? "byte[" + b.length + "]" : values[i]);
        }
        return sb.append(persisted ? "]" : ", new]").toString();
    }

    private enum NullRelation {
        INSTANCE
    }
}
