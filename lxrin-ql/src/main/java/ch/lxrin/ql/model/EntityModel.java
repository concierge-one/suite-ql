package ch.lxrin.ql.model;

import ch.lxrin.ql.entity.EntityObject;
import ch.lxrin.ql.entity.QlEntityListener;
import ch.lxrin.ql.runtime.QlException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The metadata of an entity: table, columns, relations, sequence and listener. Generated into {@code Uc_.MODEL} by
 * the annotation processor; never written by hand.
 *
 * @param <E> the definition interface, e.g. {@code Uc}
 */
public final class EntityModel<E> {

    private final Class<E> type;
    private final String table;
    private final String schema;
    private final String sequence;
    private final Class<? extends QlEntityListener<?>> listener;
    private final List<ColumnModel<?>> columns;
    private final List<RelationModel> relations;
    private final Map<String, ColumnModel<?>> columnsByName;
    private final ColumnModel<?> id;
    private final ColumnModel<?> version;
    private final Supplier<? extends EntityObject<E>> entityFactory;
    private final Function<String, ? extends QlEntity<E>> aliasFactory;

    private EntityModel(Builder<E> b) {
        this.type = b.type;
        this.table = b.table;
        this.schema = b.schema;
        this.listener = b.listener;
        this.columns = List.copyOf(b.columns);
        this.relations = List.copyOf(b.relations);
        this.entityFactory = b.entityFactory;
        this.aliasFactory = b.aliasFactory;
        Map<String, ColumnModel<?>> byName = new HashMap<>();
        ColumnModel<?> idColumn = null;
        for (ColumnModel<?> c : columns) {
            byName.put(c.nativeName(), c);
            if (c.id()) {
                idColumn = c;
            }
        }
        this.columnsByName = Collections.unmodifiableMap(byName);
        this.id = idColumn;
        if (b.version != null) {
            ColumnModel<?> v = byName.get(b.version);
            if (v == null || v.javaType() != Long.class || v.id()) {
                throw new IllegalArgumentException("@Version " + b.version + " of " + type.getName() + " must be a Long column that is not the @Id");
            }
            this.version = v;
        }
        else {
            this.version = null;
        }
        this.sequence = b.sequence == null ? null
                : b.sequence.isEmpty() ? table + "_" + idColumn.nativeName() + "_seq" : b.sequence;
    }

    /** Starts a model; used by generated code. */
    public static <E> Builder<E> builder(Class<E> type, String table) {
        return new Builder<>(type, table);
    }

    /** The definition interface. */
    public Class<E> type() {
        return type;
    }

    /** The native table name. */
    public String table() {
        return table;
    }

    /** The schema, empty for the search path. */
    public String schema() {
        return schema;
    }

    /** The sequence of the {@code @Id} column, or {@code null}. */
    public String sequence() {
        return sequence;
    }

    /** The listener class; {@link QlEntityListener.None} if none is configured. */
    public Class<? extends QlEntityListener<?>> listener() {
        return listener;
    }

    /** All columns in declaration order. */
    public List<ColumnModel<?>> columns() {
        return columns;
    }

    /** All relations in declaration order. */
    public List<RelationModel> relations() {
        return relations;
    }

    /** The column with the given native name. */
    public Optional<ColumnModel<?>> column(String nativeName) {
        return Optional.ofNullable(columnsByName.get(nativeName));
    }

    /** The {@code @Id} column, if any. */
    public Optional<ColumnModel<?>> id() {
        return Optional.ofNullable(id);
    }

    /** The {@code @Version} column, if any: {@code bigint NOT NULL DEFAULT 0} in the database. */
    public Optional<ColumnModel<?>> version() {
        return Optional.ofNullable(version);
    }

    /** The {@code @Id} column; fails for entities without one. */
    public ColumnModel<?> requireId() {
        if (id == null) {
            throw new QlException("Entity {} has no @Id column", type.getName());
        }
        return id;
    }

    /** Creates an empty, new entity object. */
    public EntityObject<E> newEntity() {
        return entityFactory.get();
    }

    /** Creates the query model with the given alias, e.g. {@code new Uc_("u")}. */
    public QlEntity<E> alias(String alias) {
        return aliasFactory.apply(alias);
    }

    @Override
    public String toString() {
        return "EntityModel[" + type.getName() + " -> " + table + "]";
    }

    /**
     * Builds an {@link EntityModel}; used by generated code.
     *
     * @param <E> the definition interface
     */
    public static final class Builder<E> {
        private final Class<E> type;
        private final String table;
        private String schema = "";
        private String sequence;
        private String version;
        private Class<? extends QlEntityListener<?>> listener = QlEntityListener.None.class;
        private final List<ColumnModel<?>> columns = new ArrayList<>();
        private final List<RelationModel> relations = new ArrayList<>();
        private Supplier<? extends EntityObject<E>> entityFactory;
        private Function<String, ? extends QlEntity<E>> aliasFactory;

        private Builder(Class<E> type, String table) {
            this.type = type;
            this.table = table;
        }

        /** Sets the schema. */
        public Builder<E> schema(String schema) {
            this.schema = schema;
            return this;
        }

        /** Sets the sequence of the id column; an empty name means {@code <table>_<column>_seq}. */
        public Builder<E> sequence(String sequence) {
            this.sequence = sequence;
            return this;
        }

        /** Marks the column with the given native name as {@code @Version}. */
        public Builder<E> version(String nativeName) {
            this.version = nativeName;
            return this;
        }

        /** Sets the listener. */
        public Builder<E> listener(Class<? extends QlEntityListener<?>> listener) {
            this.listener = listener;
            return this;
        }

        /** Adds a column. */
        public <T> Builder<E> column(String property, String nativeName, Class<T> javaType, boolean notNull, int length,
                                     boolean id, boolean insertable, boolean updatable, boolean unique) {
            columns.add(new ColumnModel<>(columns.size(), property, nativeName, javaType, notNull, length, id, insertable, updatable,
                    unique));
            return this;
        }

        /** Adds a column that is not unique; used by code generated before {@code unique} existed. */
        public <T> Builder<E> column(String property, String nativeName, Class<T> javaType, boolean notNull, int length,
                                     boolean id, boolean insertable, boolean updatable) {
            return column(property, nativeName, javaType, notNull, length, id, insertable, updatable, false);
        }

        /** Adds a relation. */
        public Builder<E> relation(String name, RelationKind kind, Class<?> target, String localColumn, String targetColumn,
                                   String joinTable, String joinColumn, String inverseJoinColumn) {
            relations.add(new RelationModel(relations.size(), name, kind, target, localColumn, targetColumn, joinTable, joinColumn,
                    inverseJoinColumn));
            return this;
        }

        /** Sets the factory of entity objects. */
        public Builder<E> entityFactory(Supplier<? extends EntityObject<E>> factory) {
            this.entityFactory = factory;
            return this;
        }

        /** Sets the factory of query models. */
        public Builder<E> aliasFactory(Function<String, ? extends QlEntity<E>> factory) {
            this.aliasFactory = factory;
            return this;
        }

        /** Builds the model. */
        public EntityModel<E> build() {
            return new EntityModel<>(this);
        }
    }
}
