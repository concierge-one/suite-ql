package ch.lxrin.ql.entity;

import ch.lxrin.ql.model.ColumnModel;
import ch.lxrin.ql.model.EntityModel;
import ch.lxrin.ql.model.QlEntity;
import ch.lxrin.ql.model.RelationModel;
import ch.lxrin.ql.query.BindList;
import ch.lxrin.ql.query.Binds;
import ch.lxrin.ql.query.Condition;
import ch.lxrin.ql.query.Conditions;
import ch.lxrin.ql.query.Contribution;
import ch.lxrin.ql.query.RenderedSql;
import ch.lxrin.ql.query.SqlBuilder;
import ch.lxrin.ql.runtime.QlException;
import ch.lxrin.ql.runtime.QlExecutor;
import ch.lxrin.ql.runtime.Values;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Loads, inserts, updates and deletes entities; behind the repositories. Internal. */
public final class Entities {

    private static final String ALIAS = "e";

    private Entities() {}

    // ---------------------------------------------------------------------------------------------------- create, keys

    /** A new, empty entity. */
    @SuppressWarnings("unchecked")
    public static <E> E create(EntityModel<E> model) {
        return (E) model.newEntity();
    }

    /** The next value of the entity's sequence. */
    public static Object nextKey(EntityModel<?> model) {
        return nextKeys(model, 1).getFirst();
    }

    /** The next {@code count} values of the entity's sequence, in one round trip. */
    public static List<Object> nextKeys(EntityModel<?> model, int count) {
        String sequence = model.sequence();
        if (sequence == null) {
            throw new QlException("{} has no @Sequence on its @Id column", model.type().getName());
        }
        String qualified = model.schema().isEmpty() ? SqlBuilder.quote(sequence)
                : SqlBuilder.quote(model.schema()) + "." + SqlBuilder.quote(sequence);
        SqlBuilder sql = new SqlBuilder().append("SELECT nextval(CAST(").appendBind(qualified, String.class).append(" AS regclass))");
        if (count > 1) {
            sql.append(" FROM generate_series(1, ").appendBind(count, Integer.class).append(')');
        }
        Class<?> keyType = model.requireId().javaType();
        return QlExecutor.query(sql.toSql(), "nextval", 0, 0, rs -> {
            List<Object> keys = new ArrayList<>(count);
            while (rs.next()) {
                keys.add(Values.convert(rs.getLong(1), keyType));
            }
            return keys;
        });
    }

    // ---------------------------------------------------------------------------------------------------- load

    /** The entity with the given key, or {@code null}. */
    public static <E> E findByKey(EntityModel<E> model, Object key) {
        if (key == null) {
            return null;
        }
        return select(model, e -> eqKey(e, key)).uniqueResult();
    }

    /** The entities with the given keys. */
    public static <E> List<E> findByKeys(EntityModel<E> model, Collection<?> keys) {
        if (keys.isEmpty()) {
            return new ArrayList<>();
        }
        @SuppressWarnings("unchecked")
        Class<Object> keyType = (Class<Object>) model.requireId().javaType();
        BindList<Object> list = new Binds().setList(keys, keyType);
        return select(model, e -> Conditions.in(e.column(model.requireId().nativeName()), list, false)).list();
    }

    /** All entities of the table, ordered by key. */
    public static <E> List<E> findAll(EntityModel<E> model) {
        QlEntity<E> e = model.alias(ALIAS);
        Contribution<E> c = new Contribution<>(model.type(), e, null);
        model.id().ifPresent(id -> c.orderBy(e.column(id.nativeName())));
        return c.list();
    }

    /** Whether an entity with the given key exists. */
    public static boolean existsByKey(EntityModel<?> model, Object key) {
        if (key == null) {
            return false;
        }
        QlEntity<?> e = model.alias(ALIAS);
        Contribution<Object> c = new Contribution<>(Object.class, e, null);
        return c.select(e.column(model.requireId().nativeName())).where(eqKey(e, key)).exists();
    }

    private static <E> Contribution<E> select(EntityModel<E> model, Function<QlEntity<E>, Condition> where) {
        QlEntity<E> e = model.alias(ALIAS);
        return new Contribution<>(model.type(), e, null).where(where.apply(e));
    }

    private static Condition eqKey(QlEntity<?> e, Object key) {
        ColumnModel<?> id = e.getModel().requireId();
        return Conditions.compare(e.column(id.nativeName()), " = ", bind(key, id.javaType()));
    }

    @SuppressWarnings("unchecked")
    private static ch.lxrin.ql.query.Param<Object> bind(Object value, Class<?> type) {
        return new Binds().set(Values.convert(value, (Class<Object>) type), (Class<Object>) type);
    }

    /** Loads the target of a relation for an entity object. */
    static Object loadRelation(EntityObject<?> owner, RelationModel relation) {
        Object value = owner.qlValue(relation);
        EntityModel<?> target = relation.targetModel();
        if (value == null) {
            return relation.kind().isSingle() ? null : new ArrayList<>();
        }
        return switch (relation.kind()) {
            case MANY_TO_ONE, ONE_TO_ONE -> loadWhere(target, relation.targetColumn(), value).uniqueResult();
            case ONE_TO_MANY -> loadWhere(target, relation.targetColumn(), value).list();
            case MANY_TO_MANY -> {
                QlEntity<?> e = target.alias(ALIAS);
                String targetColumn = relation.targetColumn();
                Contribution<?> c = new Contribution<>(target.type(), e, null).where(sql -> sql
                        .appendColumn(e, targetColumn).append(" IN (SELECT ").appendIdentifier(relation.inverseJoinColumn())
                        .append(" FROM ").appendIdentifier(relation.joinTable())
                        .append(" WHERE ").appendIdentifier(relation.joinColumn()).append(" = ")
                        .appendBind(value, value.getClass()).append(')'));
                target.id().ifPresent(id -> c.orderBy(e.column(id.nativeName())));
                yield c.list();
            }
        };
    }

    private static Contribution<?> loadWhere(EntityModel<?> model, String column, Object value) {
        QlEntity<?> e = model.alias(ALIAS);
        var field = e.column(column);
        Contribution<?> c = new Contribution<>(model.type(), e, null)
                .where(Conditions.compare(field, " = ", bind(value, field.type())));
        model.id().ifPresent(id -> c.orderBy(e.column(id.nativeName())));
        return c;
    }

    // ---------------------------------------------------------------------------------------------------- save

    /** Inserts a new or updates a loaded entity; runs the listener. */
    public static <E> E save(E entity) {
        EntityObject<E> o = object(entity);
        QlEntityListener<E> listener = Listeners.of(o.qlModel());
        if (o.qlPersisted()) {
            listener.beforeUpdate(entity);
            if (update(o)) {
                listener.afterUpdate(entity);
            }
        }
        else {
            listener.beforeInsert(entity);
            assignKeys(o.qlModel(), List.of(o));
            insertReturning(o);
            listener.afterInsert(entity);
        }
        return entity;
    }

    /** Saves all entities: inserts and updates are sent as JDBC batches, keys are taken from the sequence in one round trip. */
    public static <E> List<E> saveAll(Collection<? extends E> entities) {
        List<EntityObject<E>> inserts = new ArrayList<>();
        List<EntityObject<E>> updates = new ArrayList<>();
        for (E entity : entities) {
            EntityObject<E> o = object(entity);
            QlEntityListener<E> listener = Listeners.of(o.qlModel());
            if (o.qlPersisted()) {
                listener.beforeUpdate(entity);
                updates.add(o);
            }
            else {
                listener.beforeInsert(entity);
                inserts.add(o);
            }
        }
        if (!inserts.isEmpty()) {
            assignKeys(inserts.getFirst().qlModel(), inserts);
            batch(inserts, Entities::insertSql, "insert", false);
            for (EntityObject<E> o : inserts) {
                o.markPersisted();
            }
        }
        List<EntityObject<E>> changed = updates.stream().filter(o -> !updateColumns(o).isEmpty()).toList();
        if (!changed.isEmpty()) {
            batch(changed, Entities::updateSql, "update", true);
            for (EntityObject<E> o : changed) {
                incrementVersion(o);
                o.markPersisted();
            }
        }
        for (EntityObject<E> o : inserts) {
            Listeners.of(o.qlModel()).afterInsert(entity(o));
        }
        for (EntityObject<E> o : changed) {
            Listeners.of(o.qlModel()).afterUpdate(entity(o));
        }
        return new ArrayList<>(entities);
    }

    /** Deletes the entity by its key; runs the listener. Returns whether a row was deleted. */
    public static <E> boolean delete(E entity) {
        EntityObject<E> o = object(entity);
        EntityModel<E> model = o.qlModel();
        Object key = o.qlPersisted() ? o.qlPersistedKey() : o.qlValues()[model.requireId().index()];
        if (key == null) {
            throw new QlException("Cannot delete {}: it has no key", entity);
        }
        QlEntityListener<E> listener = Listeners.of(model);
        listener.beforeDelete(entity);
        SqlBuilder sql = new SqlBuilder().append("DELETE FROM ").appendTable(model.schema(), model.table())
                .append(" WHERE ").appendIdentifier(model.requireId().nativeName()).append(" = ").appendBind(key, model.requireId().javaType());
        int rows = QlExecutor.update(sql.toSql(), "delete");
        o.markDeleted();
        listener.afterDelete(entity);
        return rows > 0;
    }

    private static <E> void assignKeys(EntityModel<E> model, List<EntityObject<E>> objects) {
        if (model.sequence() == null) {
            return;
        }
        int idIndex = model.requireId().index();
        List<EntityObject<E>> missing = objects.stream().filter(o -> o.qlValues()[idIndex] == null).toList();
        if (missing.isEmpty()) {
            return;
        }
        List<Object> keys = nextKeys(model, missing.size());
        for (int i = 0; i < missing.size(); i++) {
            missing.get(i).qlSet(idIndex, keys.get(i));
        }
    }

    private static <E> void insertReturning(EntityObject<E> o) {
        EntityModel<E> model = o.qlModel();
        SqlBuilder sql = insertSql(o);
        sql.append(" RETURNING ");
        List<ColumnModel<?>> columns = model.columns();
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.appendIdentifier(columns.get(i).nativeName());
        }
        QlExecutor.query(sql.toSql(), "insert", 0, 0, rs -> {
            if (!rs.next()) {
                throw new QlException("INSERT INTO {} returned no row", model.table());
            }
            Object[] values = o.qlValues();
            for (int i = 0; i < columns.size(); i++) {
                values[i] = Values.read(rs, i + 1, columns.get(i).javaType());
            }
            return null;
        });
        o.markPersisted();
    }

    private static List<ColumnModel<?>> insertColumns(EntityObject<?> o) {
        validate(o);
        BitSet changed = o.qlChanged();
        List<ColumnModel<?>> result = new ArrayList<>();
        for (ColumnModel<?> c : o.qlModel().columns()) {
            if (c.insertable() && (changed.get(c.index()) || c.id() && o.qlValues()[c.index()] != null)) {
                result.add(c);
            }
        }
        return result;
    }

    private static SqlBuilder insertSql(EntityObject<?> o) {
        EntityModel<?> model = o.qlModel();
        model.version().ifPresent(v -> o.qlSet(v.index(), 0L)); // a new row starts at version 0
        List<ColumnModel<?>> columns = insertColumns(o);
        SqlBuilder sql = new SqlBuilder().append("INSERT INTO ").appendTable(model.schema(), model.table());
        if (columns.isEmpty()) {
            return sql.append(" DEFAULT VALUES");
        }
        sql.append(" (");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.appendIdentifier(columns.get(i).nativeName());
        }
        sql.append(") VALUES (");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            ColumnModel<?> c = columns.get(i);
            sql.appendBind(o.qlValues()[c.index()], c.javaType());
        }
        return sql.append(')');
    }

    private static List<ColumnModel<?>> updateColumns(EntityObject<?> o) {
        BitSet changed = o.qlChanged();
        List<ColumnModel<?>> result = new ArrayList<>();
        for (ColumnModel<?> c : o.qlModel().columns()) {
            if (c.updatable() && changed.get(c.index()) && !isVersion(o.qlModel(), c)) {
                result.add(c);
            }
        }
        return result;
    }

    private static boolean update(EntityObject<?> o) {
        if (updateColumns(o).isEmpty()) {
            return false;
        }
        int rows = QlExecutor.update(updateSql(o).toSql(), "update");
        if (rows == 0) {
            throw notUpdated(o);
        }
        incrementVersion(o);
        o.markPersisted();
        return true;
    }

    private static SqlBuilder updateSql(EntityObject<?> o) {
        validate(o);
        EntityModel<?> model = o.qlModel();
        ColumnModel<?> id = model.requireId();
        List<ColumnModel<?>> columns = updateColumns(o);
        SqlBuilder sql = new SqlBuilder().append("UPDATE ").appendTable(model.schema(), model.table()).append(" SET ");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            ColumnModel<?> c = columns.get(i);
            sql.appendIdentifier(c.nativeName()).append(" = ").appendBind(o.qlValues()[c.index()], c.javaType());
        }
        ColumnModel<?> version = model.version().orElse(null);
        if (version != null) {
            sql.append(", ").appendIdentifier(version.nativeName()).append(" = ").appendIdentifier(version.nativeName()).append(" + 1");
        }
        sql.append(" WHERE ").appendIdentifier(id.nativeName()).append(" = ").appendBind(o.qlPersistedKey(), id.javaType());
        if (version != null) {
            sql.append(" AND ").appendIdentifier(version.nativeName());
            if (o.qlPersistedVersion() == null) {
                sql.append(" IS NULL");
            }
            else {
                sql.append(" = ").appendBind(o.qlPersistedVersion(), Long.class);
            }
        }
        return sql;
    }

    private static boolean isVersion(EntityModel<?> model, ColumnModel<?> column) {
        return model.version().map(v -> v.index() == column.index()).orElse(false);
    }

    /** After a successful update: the entity carries the version the row now has. */
    private static void incrementVersion(EntityObject<?> o) {
        o.qlModel().version().ifPresent(v -> {
            Long loaded = (Long) o.qlPersistedVersion();
            o.qlLoad(v.index(), loaded == null ? 1L : loaded + 1);
        });
    }

    private static QlException notUpdated(EntityObject<?> o) {
        EntityModel<?> model = o.qlModel();
        if (model.version().isPresent()) {
            return new QlOptimisticLockException(model.table(), o.qlPersistedKey(), o.qlPersistedVersion());
        }
        return new QlException("{} with key {} does not exist (anymore)", model.type().getSimpleName(), o.qlPersistedKey());
    }

    private static <E> void batch(List<EntityObject<E>> objects, Function<EntityObject<?>, SqlBuilder> render, String kind,
                                  boolean requireRow) {
        Map<String, List<RenderedSql>> bySql = new LinkedHashMap<>();
        Map<String, List<EntityObject<E>>> owners = new LinkedHashMap<>();
        for (EntityObject<E> o : objects) {
            RenderedSql sql = render.apply(o).toSql();
            bySql.computeIfAbsent(sql.sql(), k -> new ArrayList<>()).add(sql);
            owners.computeIfAbsent(sql.sql(), k -> new ArrayList<>()).add(o);
        }
        for (Map.Entry<String, List<RenderedSql>> group : bySql.entrySet()) {
            int[] counts = QlExecutor.batch(group.getValue(), kind);
            if (requireRow) {
                for (int i = 0; i < counts.length; i++) {
                    if (counts[i] == 0) {
                        throw notUpdated(owners.get(group.getKey()).get(i));
                    }
                }
            }
        }
    }

    private static void validate(EntityObject<?> o) {
        Object[] values = o.qlValues();
        BitSet changed = o.qlChanged();
        for (ColumnModel<?> c : o.qlModel().columns()) {
            Object v = values[c.index()];
            if (c.notNull() && v == null && changed.get(c.index())) {
                // a NOT NULL column that was never set is left out of the INSERT, so the database default applies
                throw new QlValidationException("{}.{} ({}) must not be null", o.qlModel().type().getSimpleName(), c.property(), c.nativeName());
            }
            if (c.length() > 0 && v instanceof String s && s.length() > c.length()) {
                throw new QlValidationException("{}.{} ({}) is longer than {} characters: {}", o.qlModel().type().getSimpleName(),
                        c.property(), c.nativeName(), c.length(), s.length());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <E> EntityObject<E> object(E entity) {
        if (entity instanceof EntityObject<?> o) {
            return (EntityObject<E>) o;
        }
        throw new IllegalArgumentException("Not an entity created by LxrinQL: " + entity
                + "; use repository.createEntity() or load it with the repository");
    }

    @SuppressWarnings("unchecked")
    private static <E> E entity(EntityObject<E> o) {
        return (E) o;
    }
}
