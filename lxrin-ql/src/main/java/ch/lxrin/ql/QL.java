package ch.lxrin.ql;

import ch.lxrin.ql.model.QlEntity;
import ch.lxrin.ql.query.BindList;
import ch.lxrin.ql.query.Binds;
import ch.lxrin.ql.query.Condition;
import ch.lxrin.ql.query.Conditions;
import ch.lxrin.ql.query.Contribution;
import ch.lxrin.ql.query.Delete;
import ch.lxrin.ql.query.Expression;
import ch.lxrin.ql.query.Field;
import ch.lxrin.ql.query.SelectInto;
import ch.lxrin.ql.query.SortField;
import ch.lxrin.ql.query.SqlBuilder;
import ch.lxrin.ql.query.SubSelect;
import ch.lxrin.ql.query.Update;

import org.eclipse.scout.rt.shared.data.form.fields.tablefield.AbstractTableFieldBeanData;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The entry point of LxrinQL. With {@code import static ch.lxrin.ql.QL.*} every statement, condition and
 * function is at hand:
 *
 * <pre>{@code
 * Uc_ uc = new Uc_("u");
 * UcText_ ucText = new UcText_("t");
 *
 * // Scout table data
 * QL.selectInto(UcTablePageData.class, uc, (c, b) -> c
 *         .select(uc.ucNr, UcTableRowData.ucNr)
 *         .select(ucText.text, UcTableRowData.text)
 *         .leftOuterJoinImplicit(uc.joinUcText(), ucText.getAlias())
 *         .where(and(eq(uc.active, b.setBoolean(true)), eq(ucText.lang, b.setString("de")))))
 *         .into(pageData);
 *
 * // values, lists, beans, entities
 * String name = QL.createContribution(String.class, uc, (c, b) -> c
 *         .select(uc.name)
 *         .where(eq(uc.ucNr, b.setLong(nr))))
 *         .uniqueResult();
 *
 * // writes
 * QL.createUpdate(uc, (c, b) -> c.set(uc.name, b.setString("Neu")).where(eq(uc.ucNr, b.setLong(nr)))).execute();
 * QL.createDelete(uc, (c, b) -> c.where(eq(uc.active, b.setBoolean(false)))).execute();
 * }</pre>
 *
 * <p>Statements run on the connection of the current Scout transaction. The SQL is never shown, unless
 * {@code lxrin.ql.log.sql=true} is configured.</p>
 */
public final class QL {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)}");

    private QL() {}

    // ================================================================================================ statements

    /** A {@code SELECT} into a Scout table data; finish with {@code .into(new UcTablePageData())}. */
    public static <D extends AbstractTableFieldBeanData> SelectInto<D> selectInto(Class<D> type, QlEntity<?> from,
                                                                                    BiConsumer<SelectInto<D>, Binds> body) {
        return selectInto(type, from, new Binds(), body);
    }

    /** A {@code SELECT} into a Scout table data with prepared binds. */
    public static <D extends AbstractTableFieldBeanData> SelectInto<D> selectInto(Class<D> type, QlEntity<?> from, Binds binds,
                                                                                    BiConsumer<SelectInto<D>, Binds> body) {
        SelectInto<D> select = new SelectInto<>(type, from, binds);
        body.accept(select, select.binds());
        return select;
    }

    /**
     * A {@code SELECT} whose rows become {@code T}; finish with {@code .uniqueResult()}, {@code .list()},
     * {@code .list(row -> ..)}, {@code .firstResult()}, {@code .forEach(..)}, {@code .count()} or {@code .exists()}.
     */
    public static <T> Contribution<T> createContribution(Class<T> type, QlEntity<?> from, BiConsumer<Contribution<T>, Binds> body) {
        return createContribution(type, from, new Binds(), body);
    }

    /** A {@code SELECT} whose rows become {@code T}, with prepared binds. */
    public static <T> Contribution<T> createContribution(Class<T> type, QlEntity<?> from, Binds binds,
                                                         BiConsumer<Contribution<T>, Binds> body) {
        Contribution<T> select = new Contribution<>(type, from, binds);
        body.accept(select, select.binds());
        return select;
    }

    /** An {@code UPDATE}; finish with {@code .execute()}. */
    public static <E> Update<E> createUpdate(QlEntity<E> table, BiConsumer<Update<E>, Binds> body) {
        return createUpdate(table, new Binds(), body);
    }

    /** An {@code UPDATE} with prepared binds. */
    public static <E> Update<E> createUpdate(QlEntity<E> table, Binds binds, BiConsumer<Update<E>, Binds> body) {
        Update<E> update = new Update<>(table, binds);
        body.accept(update, update.binds());
        return update;
    }

    /** A {@code DELETE}; finish with {@code .execute()}. */
    public static <E> Delete<E> createDelete(QlEntity<E> table, BiConsumer<Delete<E>, Binds> body) {
        return createDelete(table, new Binds(), body);
    }

    /** A {@code DELETE} with prepared binds. */
    public static <E> Delete<E> createDelete(QlEntity<E> table, Binds binds, BiConsumer<Delete<E>, Binds> body) {
        Delete<E> delete = new Delete<>(table, binds);
        body.accept(delete, delete.binds());
        return delete;
    }

    /** A sub-query for {@code in(..)}, {@code exists(..)} or {@code asField(..)}. */
    public static SubSelect subselect(QlEntity<?> from, BiConsumer<SubSelect, Binds> body) {
        SubSelect select = new SubSelect(from, new Binds());
        body.accept(select, select.binds());
        return select;
    }

    // ================================================================================================ conditions

    /** {@code a AND b AND ..}; {@link Condition#NONE} is left out. */
    public static Condition and(Condition... conditions) {
        return Conditions.junction(" AND ", List.of(conditions));
    }

    /** {@code a AND b AND ..} of a list. */
    public static Condition and(Collection<Condition> conditions) {
        return Conditions.junction(" AND ", new ArrayList<>(conditions));
    }

    /** {@code a OR b OR ..}; {@link Condition#NONE} is left out. */
    public static Condition or(Condition... conditions) {
        return Conditions.junction(" OR ", List.of(conditions));
    }

    /** {@code a OR b OR ..} of a list. */
    public static Condition or(Collection<Condition> conditions) {
        return Conditions.junction(" OR ", new ArrayList<>(conditions));
    }

    /** {@code NOT (c)}. */
    public static Condition not(Condition condition) {
        return Conditions.not(condition);
    }

    /** The condition if {@code test} is true, otherwise {@link Condition#NONE}: for optional search fields. */
    public static Condition when(boolean test, Supplier<Condition> condition) {
        return test ? condition.get() : Condition.NONE;
    }

    /** The condition if {@code test} is true, otherwise {@link Condition#NONE}. */
    public static Condition when(boolean test, Condition condition) {
        return test ? condition : Condition.NONE;
    }

    /** {@code a = b}; a bind with value {@code null} gives {@code a IS NULL}. */
    public static <T> Condition eq(Field<T> left, Field<? extends T> right) {
        return Conditions.compare(left, " = ", right);
    }

    /** {@code a = ?}; {@code null} gives {@code a IS NULL}. */
    public static <T> Condition eq(Field<T> left, T value) {
        return eq(left, bind(left, value));
    }

    /** {@code a <> b}; a bind with value {@code null} gives {@code a IS NOT NULL}. */
    public static <T> Condition ne(Field<T> left, Field<? extends T> right) {
        return Conditions.compare(left, " <> ", right);
    }

    /** {@code a <> ?}. */
    public static <T> Condition ne(Field<T> left, T value) {
        return ne(left, bind(left, value));
    }

    /** {@code a IS DISTINCT FROM b}: like {@code <>}, but {@code NULL} counts as a value. */
    public static <T> Condition isDistinctFrom(Field<T> left, Field<? extends T> right) {
        return Conditions.compare(left, " IS DISTINCT FROM ", right);
    }

    /** {@code a < b}. */
    public static <T> Condition lt(Field<T> left, Field<? extends T> right) {
        return Conditions.compare(left, " < ", right);
    }

    /** {@code a < ?}. */
    public static <T> Condition lt(Field<T> left, T value) {
        return lt(left, bind(left, value));
    }

    /** {@code a <= b}. */
    public static <T> Condition le(Field<T> left, Field<? extends T> right) {
        return Conditions.compare(left, " <= ", right);
    }

    /** {@code a <= ?}. */
    public static <T> Condition le(Field<T> left, T value) {
        return le(left, bind(left, value));
    }

    /** {@code a > b}. */
    public static <T> Condition gt(Field<T> left, Field<? extends T> right) {
        return Conditions.compare(left, " > ", right);
    }

    /** {@code a > ?}. */
    public static <T> Condition gt(Field<T> left, T value) {
        return gt(left, bind(left, value));
    }

    /** {@code a >= b}. */
    public static <T> Condition ge(Field<T> left, Field<? extends T> right) {
        return Conditions.compare(left, " >= ", right);
    }

    /** {@code a >= ?}. */
    public static <T> Condition ge(Field<T> left, T value) {
        return ge(left, bind(left, value));
    }

    /** {@code a BETWEEN low AND high}. */
    public static <T> Condition between(Field<T> field, Field<? extends T> low, Field<? extends T> high) {
        return sql -> sql.append(field).append(" BETWEEN ").append(low).append(" AND ").append(high);
    }

    /** {@code a BETWEEN ? AND ?}. */
    public static <T> Condition between(Field<T> field, T low, T high) {
        return between(field, bind(field, low), bind(field, high));
    }

    /** {@code a LIKE pattern}. */
    public static Condition like(Field<String> field, Field<String> pattern) {
        return Conditions.compare(field, " LIKE ", pattern);
    }

    /** {@code a LIKE ?}. */
    public static Condition like(Field<String> field, String pattern) {
        return like(field, bind(field, pattern));
    }

    /** {@code a NOT LIKE pattern}. */
    public static Condition notLike(Field<String> field, Field<String> pattern) {
        return Conditions.compare(field, " NOT LIKE ", pattern);
    }

    /** {@code a ILIKE pattern}: {@code LIKE} ignoring case. */
    public static Condition ilike(Field<String> field, Field<String> pattern) {
        return Conditions.compare(field, " ILIKE ", pattern);
    }

    /** {@code a ILIKE ?}. */
    public static Condition ilike(Field<String> field, String pattern) {
        return ilike(field, bind(field, pattern));
    }

    /** {@code a ILIKE '%text%'}, with {@code %} and {@code _} in the text matched literally: for Scout search fields. */
    public static Condition containsIgnoreCase(Field<String> field, String text) {
        return ilike(field, "%" + escapeLike(text) + "%");
    }

    /** {@code a ILIKE 'text%'}, with {@code %} and {@code _} in the text matched literally. */
    public static Condition startsWithIgnoreCase(Field<String> field, String text) {
        return ilike(field, escapeLike(text) + "%");
    }

    /** Escapes {@code %}, {@code _} and {@code \} for a {@code LIKE} pattern. */
    public static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** {@code a IS NULL}. */
    public static Condition isNull(Field<?> field) {
        return Conditions.isNull(field);
    }

    /** {@code a IS NOT NULL}. */
    public static Condition isNotNull(Field<?> field) {
        return Conditions.isNotNull(field);
    }

    /** {@code a IS TRUE}. */
    public static Condition isTrue(Field<Boolean> field) {
        return sql -> sql.append(field).append(" IS TRUE");
    }

    /** {@code a IS NOT TRUE}: false or {@code NULL}. */
    public static Condition isNotTrue(Field<Boolean> field) {
        return sql -> sql.append(field).append(" IS NOT TRUE");
    }

    /** {@code a = ANY(?)}: {@code in(uc.ucNr, b.setLongList(nrs))}. An empty list matches nothing. */
    public static <T> Condition in(Field<T> field, BindList<? extends T> values) {
        return Conditions.in(field, values, false);
    }

    /** {@code a = ANY(?)} with the values bound as one array. */
    public static <T> Condition in(Field<T> field, Collection<? extends T> values) {
        return in(field, new Binds().setList(values, field.type()));
    }

    /** {@code a IN (SELECT ..)}. */
    public static Condition in(Field<?> field, SubSelect subSelect) {
        return Conditions.in(field, subSelect, false);
    }

    /** {@code a <> ALL(?)}: not in the list. An empty list matches everything. */
    public static <T> Condition notIn(Field<T> field, BindList<? extends T> values) {
        return Conditions.in(field, values, true);
    }

    /** {@code a <> ALL(?)} with the values bound as one array. */
    public static <T> Condition notIn(Field<T> field, Collection<? extends T> values) {
        return notIn(field, new Binds().setList(values, field.type()));
    }

    /** {@code a NOT IN (SELECT ..)}. */
    public static Condition notIn(Field<?> field, SubSelect subSelect) {
        return Conditions.in(field, subSelect, true);
    }

    /** {@code EXISTS (SELECT ..)}. */
    public static Condition exists(SubSelect subSelect) {
        return Conditions.exists(subSelect, false);
    }

    /** {@code NOT EXISTS (SELECT ..)}. */
    public static Condition notExists(SubSelect subSelect) {
        return Conditions.exists(subSelect, true);
    }

    /** A condition written in SQL; {@code {0}}, {@code {1}} are replaced by the fields: {@code sqlCondition("{0} @> {1}", a, b)}. */
    public static Condition sqlCondition(String template, Field<?>... args) {
        Field<Boolean> f = sql(Boolean.class, template, args);
        return f::appendTo;
    }

    // ================================================================================================ sorting

    /** {@code field ASC}. */
    public static SortField asc(Field<?> field) {
        return field.asc();
    }

    /** {@code field DESC}. */
    public static SortField desc(Field<?> field) {
        return field.desc();
    }

    // ================================================================================================ functions

    /** {@code count(*)}. */
    public static Field<Long> count() {
        return new Expression<>(Long.class, sql -> sql.append("count(*)"));
    }

    /** {@code count(field)}: rows where the field is not {@code NULL}. */
    public static Field<Long> count(Field<?> field) {
        return function(Long.class, "count", field);
    }

    /** {@code count(DISTINCT field)}. */
    public static Field<Long> countDistinct(Field<?> field) {
        return new Expression<>(Long.class, sql -> sql.append("count(DISTINCT ").append(field).append(')'));
    }

    /** {@code sum(field)}. */
    public static <T extends Number> Field<T> sum(Field<T> field) {
        return function(field.type(), "sum", field);
    }

    /** {@code avg(field)}. */
    public static Field<BigDecimal> avg(Field<? extends Number> field) {
        return function(BigDecimal.class, "avg", field);
    }

    /** {@code min(field)}. */
    public static <T> Field<T> min(Field<T> field) {
        return function(field.type(), "min", field);
    }

    /** {@code max(field)}. */
    public static <T> Field<T> max(Field<T> field) {
        return function(field.type(), "max", field);
    }

    /** {@code coalesce(a, b, ..)}: the first value that is not {@code NULL}. */
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T> Field<T> coalesce(Field<T> field, Field<? extends T>... fallbacks) {
        List<Field<?>> args = new ArrayList<>();
        args.add(field);
        args.addAll(List.of(fallbacks));
        return function(field.type(), "coalesce", args.toArray(Field<?>[]::new));
    }

    /** {@code coalesce(a, ?)}. */
    public static <T> Field<T> coalesce(Field<T> field, T fallback) {
        return function(field.type(), "coalesce", field, bind(field, fallback));
    }

    /** {@code lower(field)}. */
    public static Field<String> lower(Field<String> field) {
        return function(String.class, "lower", field);
    }

    /** {@code upper(field)}. */
    public static Field<String> upper(Field<String> field) {
        return function(String.class, "upper", field);
    }

    /** {@code trim(field)}. */
    public static Field<String> trim(Field<String> field) {
        return function(String.class, "trim", field);
    }

    /** {@code length(field)}. */
    public static Field<Integer> length(Field<String> field) {
        return function(Integer.class, "length", field);
    }

    /** {@code concat(a, b, ..)}: {@code NULL}s count as empty strings. */
    public static Field<String> concat(Field<?>... fields) {
        return function(String.class, "concat", fields);
    }

    /** {@code concat_ws(separator, a, b, ..)}: joins the values that are not {@code NULL}. */
    public static Field<String> concatWs(String separator, Field<?>... fields) {
        Field<?>[] args = new Field<?>[fields.length + 1];
        args[0] = new Binds().setString(separator);
        System.arraycopy(fields, 0, args, 1, fields.length);
        return function(String.class, "concat_ws", args);
    }

    /** {@code string_agg(field, separator)}. */
    public static Field<String> stringAgg(Field<String> field, String separator) {
        return function(String.class, "string_agg", field, new Binds().setString(separator));
    }

    /** {@code now()} as {@code java.util.Date}, as Scout's date fields use it. */
    public static Field<Date> now() {
        return new Expression<>(Date.class, sql -> sql.append("now()"));
    }

    /** {@code now()} as {@code Instant}. */
    public static Field<Instant> nowInstant() {
        return new Expression<>(Instant.class, sql -> sql.append("now()"));
    }

    /** {@code current_date}. */
    public static Field<LocalDate> currentDate() {
        return new Expression<>(LocalDate.class, sql -> sql.append("current_date"));
    }

    /** {@code a + b}. */
    public static <T extends Number> Field<T> plus(Field<T> left, Field<? extends T> right) {
        return new Expression<>(left.type(), sql -> sql.append('(').append(left).append(" + ").append(right).append(')'));
    }

    /** {@code a + ?}. */
    public static <T extends Number> Field<T> plus(Field<T> left, T right) {
        return plus(left, bind(left, right));
    }

    /** {@code a - b}. */
    public static <T extends Number> Field<T> minus(Field<T> left, Field<? extends T> right) {
        return new Expression<>(left.type(), sql -> sql.append('(').append(left).append(" - ").append(right).append(')'));
    }

    /** {@code a - ?}. */
    public static <T extends Number> Field<T> minus(Field<T> left, T right) {
        return minus(left, bind(left, right));
    }

    /** {@code CASE WHEN condition THEN value ..}: {@code caseWhen(isTrue(uc.active), "Aktiv").otherwise("Inaktiv")}. */
    public static <T> CaseWhen<T> caseWhen(Condition condition, Field<T> value) {
        return new CaseWhen<T>(value.type()).when(condition, value);
    }

    /** {@code CASE WHEN condition THEN ? ..}. */
    @SuppressWarnings("unchecked")
    public static <T> CaseWhen<T> caseWhen(Condition condition, T value) {
        Class<T> type = (Class<T>) value.getClass();
        return new CaseWhen<>(type).when(condition, new Binds().set(value, type));
    }

    /** Any PostgreSQL function: {@code function(String.class, "to_char", uc.createdAt, b.setString("YYYY"))}. */
    public static <T> Field<T> function(Class<T> type, String name, Field<?>... args) {
        return new Expression<>(type, sql -> {
            sql.append(name).append('(');
            for (int i = 0; i < args.length; i++) {
                if (i > 0) {
                    sql.append(", ");
                }
                sql.append(args[i]);
            }
            sql.append(')');
        });
    }

    /** A field written in SQL; {@code {0}}, {@code {1}} are replaced by the fields: {@code sql(Long.class, "{0} * 2", uc.ucNr)}. */
    public static <T> Field<T> sql(Class<T> type, String template, Field<?>... args) {
        return new Expression<>(type, sql -> {
            Matcher m = PLACEHOLDER.matcher(template);
            int last = 0;
            while (m.find()) {
                sql.append(template.substring(last, m.start()));
                sql.append(args[Integer.parseInt(m.group(1))]);
                last = m.end();
            }
            sql.append(template.substring(last));
        });
    }

    private static <T> Field<T> bind(Field<T> like, T value) {
        return new Binds().setLike(like, value);
    }

    /**
     * A {@code CASE} expression.
     *
     * @param <T> the result type
     */
    public static final class CaseWhen<T> implements Field<T> {
        private final Class<T> type;
        private final List<Condition> conditions = new ArrayList<>();
        private final List<Field<? extends T>> values = new ArrayList<>();
        private Field<? extends T> otherwise;

        private CaseWhen(Class<T> type) {
            this.type = type;
        }

        /** {@code WHEN condition THEN value}. */
        public CaseWhen<T> when(Condition condition, Field<? extends T> value) {
            conditions.add(condition);
            values.add(value);
            return this;
        }

        /** {@code WHEN condition THEN ?}. */
        public CaseWhen<T> when(Condition condition, T value) {
            return when(condition, new Binds().set(value, type));
        }

        /** {@code ELSE value}. */
        public CaseWhen<T> otherwise(Field<? extends T> value) {
            otherwise = value;
            return this;
        }

        /** {@code ELSE ?}. */
        public CaseWhen<T> otherwise(T value) {
            return otherwise(new Binds().set(value, type));
        }

        @Override
        public Class<T> type() {
            return type;
        }

        @Override
        public void appendTo(SqlBuilder sql) {
            sql.append("CASE");
            for (int i = 0; i < conditions.size(); i++) {
                sql.append(" WHEN ").append(conditions.get(i)).append(" THEN ").append(values.get(i));
            }
            if (otherwise != null) {
                sql.append(" ELSE ").append(otherwise);
            }
            sql.append(" END");
        }
    }
}
