package ch.lxrin.ql.query;

import ch.lxrin.ql.entity.EntityObject;
import ch.lxrin.ql.model.EntityModels;
import ch.lxrin.ql.model.QlEntity;
import ch.lxrin.ql.runtime.PropertyAccess;
import ch.lxrin.ql.runtime.QlException;
import ch.lxrin.ql.runtime.QlExecutor;
import ch.lxrin.ql.runtime.Values;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * A {@code SELECT} whose rows become Java objects. Created by {@code QL.createContribution(type, from, (c, b) -> ..)};
 * the end of the statement says what comes back:
 *
 * <pre>{@code
 * String name      = QL.createContribution(String.class, uc, (c, b) -> c.select(uc.name).where(eq(uc.ucNr, b.setLong(1L)))).uniqueResult();
 * List<Long> nrs   = QL.createContribution(Long.class, uc, (c, b) -> c.select(uc.ucNr)).list();
 * List<Uc> ucs     = QL.createContribution(Uc.class, uc, (c, b) -> c.where(isTrue(uc.active))).list();
 * List<UcBean> l   = QL.createContribution(UcBean.class, uc, (c, b) -> c.select(uc.name, UcBean::setName)).list();
 * List<Triple> l2  = QL.createContribution(Object.class, uc, (c, b) -> c.select(uc.ucNr).select(uc.name))
 *                        .list(row -> new Triple(row.get(uc.ucNr), row.get(uc.name)));
 * }</pre>
 *
 * <p>How rows are mapped to {@code T}:</p>
 * <ul>
 * <li>no {@code select(..)} and {@code T} is the entity of the {@code FROM} table: all columns, one entity per row</li>
 * <li>{@code select(field, setter)} or {@code select(field, "property")}: a new {@code T} per row, filled through the setters</li>
 * <li>one {@code select(field)}: the value, converted to {@code T}</li>
 * <li>several {@code select(field)}: a record {@code T} with as many components, or {@code Object[]} for {@code Object.class}</li>
 * <li>{@code list(row -> ..)} and {@code uniqueResult(row -> ..)} map each row yourself</li>
 * </ul>
 *
 * @param <T> the type of a result row
 */
public final class Contribution<T> extends AbstractSelect<Contribution<T>> {

    private static final int STREAM_FETCH_SIZE = 500;

    private final Class<T> type;

    /** Use {@code QL.createContribution(..)}. */
    public Contribution(Class<T> type, QlEntity<?> from, Binds binds) {
        super(from, binds);
        this.type = type;
    }

    /** Selects a field; its value is the row's value (one field) or a record component (several fields). */
    public Contribution<T> select(Field<?> field) {
        selections.add(new Selection(field, null));
        return this;
    }

    /** Selects several fields. */
    public Contribution<T> select(Field<?>... fields) {
        for (Field<?> f : fields) {
            select(f);
        }
        return this;
    }

    /** Selects a field into a property of {@code T}: {@code select(uc.name, UcBean::setName)}. */
    public <V> Contribution<T> select(Field<V> field, BiConsumer<? super T, ? super V> setter) {
        selections.add(new Selection(field, setter));
        return this;
    }

    /** Selects a field into the property of {@code T} with the given name: {@code select(uc.name, "name")}. */
    public Contribution<T> select(Field<?> field, String property) {
        selections.add(new Selection(field, property));
        return this;
    }

    // ---------------------------------------------------------------------------------------------------- results

    /** All rows. */
    public List<T> list() {
        return list(mapper());
    }

    /** All rows, mapped by the given function. */
    public <R> List<R> list(RowMapper<R> mapper) {
        List<Field<?>> fields = selectList();
        return QlExecutor.query(render(), "select", 0, 0, rs -> {
            List<R> result = new ArrayList<>();
            while (rs.next()) {
                result.add(mapper.map(read(rs, fields)));
            }
            return result;
        });
    }

    /** The only row, {@code null} if there is none; fails if there are several. */
    public T uniqueResult() {
        return uniqueResult(mapper());
    }

    /** The only row mapped by the given function, {@code null} if there is none; fails if there are several. */
    public <R> R uniqueResult(RowMapper<R> mapper) {
        List<Field<?>> fields = selectList();
        return QlExecutor.query(render(), "select", 2, 0, rs -> {
            if (!rs.next()) {
                return null;
            }
            R result = mapper.map(read(rs, fields));
            if (rs.next()) {
                throw new QlException("uniqueResult() found more than one row: {}", this);
            }
            return result;
        });
    }

    /** The only row, if any; fails if there are several. */
    public Optional<T> optional() {
        return Optional.ofNullable(uniqueResult());
    }

    /** The first row, {@code null} if there is none. */
    public T firstResult() {
        RowMapper<T> mapper = mapper();
        List<Field<?>> fields = selectList();
        return QlExecutor.query(render(), "select", 1, 0, rs -> rs.next() ? mapper.map(read(rs, fields)) : null);
    }

    /** Streams all rows without holding them in memory, for large results. */
    public void forEach(Consumer<? super T> action) {
        RowMapper<T> mapper = mapper();
        List<Field<?>> fields = selectList();
        QlExecutor.query(render(), "select", 0, STREAM_FETCH_SIZE, rs -> {
            while (rs.next()) {
                action.accept(mapper.map(read(rs, fields)));
            }
            return null;
        });
    }

    /** {@code SELECT count(*) FROM (..)}: the number of rows the query returns. */
    public long count() {
        SqlBuilder sql = new SqlBuilder().append("SELECT count(*) FROM (");
        appendTo(sql);
        sql.append(") q");
        return QlExecutor.query(sql.toSql(), "select", 0, 0, rs -> {
            rs.next();
            return rs.getLong(1);
        });
    }

    /** {@code SELECT EXISTS (..)}: whether the query returns a row. */
    public boolean exists() {
        SqlBuilder sql = new SqlBuilder().append("SELECT EXISTS (");
        appendTo(sql);
        sql.append(')');
        return QlExecutor.query(sql.toSql(), "select", 0, 0, rs -> {
            rs.next();
            return rs.getBoolean(1);
        });
    }

    // ---------------------------------------------------------------------------------------------------- mapping

    private boolean selectsEntity() {
        return selections.isEmpty() && EntityModels.isEntity(type) && from.getModel().type() == type;
    }

    @Override
    protected List<Field<?>> selectList() {
        if (selectsEntity()) {
            return new ArrayList<>(from.columns());
        }
        if (selections.isEmpty()) {
            throw new IllegalStateException("Nothing selected: add select(..), or use " + from.getModel().type().getSimpleName()
                    + ".class to load entities");
        }
        return super.selectList();
    }

    private static QlRow read(ResultSet rs, List<Field<?>> fields) throws java.sql.SQLException {
        Object[] values = new Object[fields.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = Values.read(rs, i + 1, fields.get(i).type());
        }
        return new QlRow(fields, values);
    }

    @SuppressWarnings("unchecked")
    private RowMapper<T> mapper() {
        if (selectsEntity()) {
            var model = from.getModel();
            return row -> (T) EntityObject.loaded(model, row.toArray());
        }
        boolean anyTarget = selections.stream().anyMatch(s -> s.target() != null);
        if (anyTarget) {
            return beanMapper();
        }
        if (selections.size() == 1) {
            if (type == Object.class) {
                return row -> (T) row.get(0);
            }
            return row -> Values.convert(row.get(0), type);
        }
        if (type.isRecord() && type.getRecordComponents().length == selections.size()) {
            return recordMapper();
        }
        if (type == Object.class || type == Object[].class) {
            return row -> (T) row.toArray();
        }
        throw new IllegalStateException(selections.size() + " fields selected into " + type.getName()
                + ": use a record with " + selections.size() + " components, select(field, setter), or list(row -> ..)");
    }

    private RowMapper<T> beanMapper() {
        for (Selection s : selections) {
            if (s.target() == null) {
                throw new IllegalStateException(s.field() + " has no target: use select(field, setter) for every field");
            }
        }
        Constructor<T> constructor;
        try {
            constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
        }
        catch (NoSuchMethodException e) {
            throw new IllegalStateException(type.getName() + " needs a constructor without parameters", e);
        }
        return row -> {
            T bean;
            try {
                bean = constructor.newInstance();
            }
            catch (ReflectiveOperationException e) {
                throw new QlException("Cannot create {}", type.getName(), e);
            }
            for (int i = 0; i < selections.size(); i++) {
                apply(bean, selections.get(i).target(), row.get(i));
            }
            return bean;
        };
    }

    @SuppressWarnings("unchecked")
    private static <B> void apply(B bean, Object target, Object value) {
        if (target instanceof String property) {
            PropertyAccess.set(bean, property, value);
        }
        else {
            ((BiConsumer<B, Object>) target).accept(bean, value);
        }
    }

    private RowMapper<T> recordMapper() {
        RecordComponent[] components = type.getRecordComponents();
        Class<?>[] types = new Class<?>[components.length];
        for (int i = 0; i < components.length; i++) {
            types[i] = components[i].getType();
        }
        Constructor<T> constructor;
        try {
            constructor = type.getDeclaredConstructor(types);
            constructor.setAccessible(true);
        }
        catch (NoSuchMethodException e) {
            throw new IllegalStateException("No canonical constructor in " + type.getName(), e);
        }
        return row -> {
            Object[] args = new Object[types.length];
            for (int i = 0; i < args.length; i++) {
                args[i] = Values.convert(row.get(i), Values.boxed(types[i]));
            }
            try {
                return constructor.newInstance(args);
            }
            catch (ReflectiveOperationException e) {
                throw new QlException("Cannot create {}", type.getName(), e);
            }
        };
    }
}
