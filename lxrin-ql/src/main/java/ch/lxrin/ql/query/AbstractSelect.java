package ch.lxrin.ql.query;

import ch.lxrin.ql.model.QlEntity;
import ch.lxrin.ql.model.Relation;
import ch.lxrin.ql.model.RelationModel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * What every {@code SELECT} has: {@code FROM}, joins, {@code WHERE}, {@code GROUP BY}, {@code HAVING},
 * {@code ORDER BY}, {@code LIMIT}/{@code OFFSET} and locks.
 *
 * @param <SELF> the concrete statement type
 */
public abstract class AbstractSelect<SELF extends AbstractSelect<SELF>> {

    /** One element of the select list and where its value goes. */
    protected record Selection(Field<?> field, Object target) {
    }

    private record Join(String keyword, Consumer<SqlBuilder> table, String alias, Condition on) {
    }

    /** The {@code FROM} table. */
    protected final QlEntity<?> from;
    /** The binds of this statement. */
    protected final Binds binds;
    /** The select list. */
    protected final List<Selection> selections = new ArrayList<>();

    private final List<Join> joins = new ArrayList<>();
    private final Set<String> aliases = new HashSet<>();
    private final List<Condition> where = new ArrayList<>();
    private final List<Field<?>> groupBy = new ArrayList<>();
    private final List<Condition> having = new ArrayList<>();
    private final List<SortField> orderBy = new ArrayList<>();
    private boolean distinct;
    private Integer limit;
    private Integer offset;
    private String lock;

    /** Creates the statement. */
    protected AbstractSelect(QlEntity<?> from, Binds binds) {
        if (from == null) {
            throw new IllegalArgumentException("from must not be null");
        }
        this.from = from;
        this.binds = binds == null ? new Binds() : binds;
        aliases.add(from.getAlias());
    }

    /** Returns this. */
    @SuppressWarnings("unchecked")
    protected final SELF self() {
        return (SELF) this;
    }

    // ---------------------------------------------------------------------------------------------------- joins

    /** {@code JOIN target ON on}. */
    public SELF join(QlEntity<?> target, Condition on) {
        return addJoin("JOIN", target, on);
    }

    /** {@code JOIN .. ON on}; the joined table is the one in {@code on} that is not yet part of the query. */
    public SELF join(Condition on) {
        return addJoin("JOIN", inferTarget(on), on);
    }

    /** {@code LEFT OUTER JOIN target ON on}. */
    public SELF leftOuterJoin(QlEntity<?> target, Condition on) {
        return addJoin("LEFT OUTER JOIN", target, on);
    }

    /** {@code LEFT OUTER JOIN .. ON on}; the joined table is inferred from {@code on}. */
    public SELF leftOuterJoin(Condition on) {
        return addJoin("LEFT OUTER JOIN", inferTarget(on), on);
    }

    /** {@code RIGHT OUTER JOIN target ON on}. */
    public SELF rightOuterJoin(QlEntity<?> target, Condition on) {
        return addJoin("RIGHT OUTER JOIN", target, on);
    }

    /** {@code RIGHT OUTER JOIN .. ON on}; the joined table is inferred from {@code on}. */
    public SELF rightOuterJoin(Condition on) {
        return addJoin("RIGHT OUTER JOIN", inferTarget(on), on);
    }

    /** {@code FULL OUTER JOIN target ON on}. */
    public SELF fullOuterJoin(QlEntity<?> target, Condition on) {
        return addJoin("FULL OUTER JOIN", target, on);
    }

    /** {@code CROSS JOIN target}. */
    public SELF crossJoin(QlEntity<?> target) {
        return addJoin("CROSS JOIN", target, null);
    }

    /**
     * Joins along a relation declared on the entity, {@code ON} comes from the annotation:
     * {@code .joinImplicit(uc.joinUcText(), ucText.getAlias())}.
     */
    public SELF joinImplicit(Relation<?> relation, String alias) {
        return implicit("JOIN", relation, alias);
    }

    /** Like {@link #joinImplicit(Relation, String)}, with the alias of the given query model. */
    public SELF joinImplicit(Relation<?> relation, QlEntity<?> target) {
        return implicit("JOIN", relation, target.getAlias());
    }

    /** {@code LEFT OUTER JOIN} along a declared relation: {@code .leftOuterJoinImplicit(uc.joinUcText(), "t")}. */
    public SELF leftOuterJoinImplicit(Relation<?> relation, String alias) {
        return implicit("LEFT OUTER JOIN", relation, alias);
    }

    /** Like {@link #leftOuterJoinImplicit(Relation, String)}, with the alias of the given query model. */
    public SELF leftOuterJoinImplicit(Relation<?> relation, QlEntity<?> target) {
        return implicit("LEFT OUTER JOIN", relation, target.getAlias());
    }

    private SELF implicit(String keyword, Relation<?> relation, String alias) {
        QlEntity<?> source = relation.source();
        requireKnown(source);
        RelationModel m = relation.model();
        QlEntity<?> target = relation.target(alias);
        String local = m.localColumn(source.getModel());
        switch (m.kind()) {
            case MANY_TO_ONE, ONE_TO_ONE, ONE_TO_MANY -> {
                String targetColumn = m.targetColumn();
                addJoin(keyword, target, sql -> sql.appendColumn(target, targetColumn).append(" = ").appendColumn(source, local));
            }
            case MANY_TO_MANY -> {
                String link = alias + "_link";
                String targetColumn = m.targetColumn();
                register(link);
                joins.add(new Join(keyword, sql -> sql.appendIdentifier(m.joinTable()).append(' ').appendIdentifier(link), link,
                        sql -> sql.appendIdentifier(link).append('.').appendIdentifier(m.joinColumn()).append(" = ")
                                .appendColumn(source, local)));
                addJoin(keyword, target, sql -> sql.appendColumn(target, targetColumn).append(" = ")
                        .appendIdentifier(link).append('.').appendIdentifier(m.inverseJoinColumn()));
            }
        }
        return self();
    }

    private SELF addJoin(String keyword, QlEntity<?> target, Condition on) {
        register(target.getAlias());
        joins.add(new Join(keyword, target::appendTableTo, target.getAlias(), on));
        return self();
    }

    private void register(String alias) {
        if (!aliases.add(alias)) {
            throw new IllegalArgumentException("Alias '" + alias + "' is used twice in the query");
        }
    }

    private void requireKnown(QlEntity<?> entity) {
        if (!aliases.contains(entity.getAlias())) {
            throw new IllegalArgumentException("Join from '" + entity + "', which is not part of the query yet");
        }
    }

    private QlEntity<?> inferTarget(Condition on) {
        SqlBuilder probe = new SqlBuilder();
        on.appendTo(probe);
        List<QlEntity<?>> unknown = new ArrayList<>();
        for (QlEntity<?> e : probe.referencedEntities()) {
            if (!aliases.contains(e.getAlias()) && unknown.stream().noneMatch(u -> u.getAlias().equals(e.getAlias()))) {
                unknown.add(e);
            }
        }
        if (unknown.size() != 1) {
            throw new IllegalArgumentException("join(condition) needs exactly one table that is not yet part of the query, found "
                    + unknown + "; use join(table, condition)");
        }
        return unknown.getFirst();
    }

    // ---------------------------------------------------------------------------------------------------- clauses

    /** Adds a {@code WHERE} condition; several calls are joined with {@code AND}. */
    public SELF where(Condition condition) {
        where.add(condition);
        return self();
    }

    /** {@code GROUP BY}. */
    public SELF groupBy(Field<?>... fields) {
        groupBy.addAll(List.of(fields));
        return self();
    }

    /** {@code HAVING}; several calls are joined with {@code AND}. */
    public SELF having(Condition condition) {
        having.add(condition);
        return self();
    }

    /** {@code ORDER BY}: {@code orderBy(asc(uc.name), desc(uc.ucNr))}. */
    public SELF orderBy(SortField... sortFields) {
        orderBy.addAll(List.of(sortFields));
        return self();
    }

    /** {@code ORDER BY field ASC, ..}. */
    public SELF orderBy(Field<?>... fields) {
        for (Field<?> f : fields) {
            orderBy.add(f.asc());
        }
        return self();
    }

    /** {@code SELECT DISTINCT}. */
    public SELF distinct() {
        distinct = true;
        return self();
    }

    /** {@code LIMIT n}. */
    public SELF limit(int n) {
        limit = n;
        return self();
    }

    /** {@code OFFSET n}. */
    public SELF offset(int n) {
        offset = n;
        return self();
    }

    /** {@code FOR UPDATE}. */
    public SELF forUpdate() {
        lock = "FOR UPDATE";
        return self();
    }

    /** {@code FOR UPDATE NOWAIT}. */
    public SELF forUpdateNoWait() {
        lock = "FOR UPDATE NOWAIT";
        return self();
    }

    /** {@code FOR UPDATE SKIP LOCKED}: for work queues. */
    public SELF forUpdateSkipLocked() {
        lock = "FOR UPDATE SKIP LOCKED";
        return self();
    }

    /** {@code FOR SHARE}. */
    public SELF forShare() {
        lock = "FOR SHARE";
        return self();
    }

    /** The binds of this statement. */
    public Binds binds() {
        return binds;
    }

    /** Whether an explicit {@code LIMIT} was set. */
    protected boolean hasLimit() {
        return limit != null;
    }

    // ---------------------------------------------------------------------------------------------------- render

    /** The fields of the select list; subclasses may add defaults, e.g. all columns of an entity. */
    protected List<Field<?>> selectList() {
        List<Field<?>> fields = new ArrayList<>(selections.size());
        for (Selection s : selections) {
            fields.add(s.field());
        }
        return fields;
    }

    /** Renders the statement. */
    public void appendTo(SqlBuilder sql) {
        List<Field<?>> fields = selectList();
        if (fields.isEmpty()) {
            throw new IllegalStateException("Nothing selected: add select(..)");
        }
        sql.append(distinct ? "SELECT DISTINCT " : "SELECT ").appendList(fields);
        sql.append(" FROM ");
        from.appendTableTo(sql);
        for (Join j : joins) {
            sql.append(' ').append(j.keyword()).append(' ');
            j.table().accept(sql);
            if (j.on() != null) {
                sql.append(" ON ");
                j.on().appendTo(sql);
            }
        }
        Condition w = Condition.all(where);
        if (w != Condition.NONE) {
            sql.append(" WHERE ").append(w);
        }
        if (!groupBy.isEmpty()) {
            sql.append(" GROUP BY ").appendList(groupBy);
        }
        Condition h = Condition.all(having);
        if (h != Condition.NONE) {
            sql.append(" HAVING ").append(h);
        }
        if (!orderBy.isEmpty()) {
            sql.append(" ORDER BY ");
            for (int i = 0; i < orderBy.size(); i++) {
                if (i > 0) {
                    sql.append(", ");
                }
                orderBy.get(i).appendTo(sql);
            }
        }
        if (limit != null) {
            sql.append(" LIMIT ").append(Integer.toString(limit));
        }
        if (offset != null) {
            sql.append(" OFFSET ").append(Integer.toString(offset));
        }
        if (lock != null) {
            sql.append(' ').append(lock);
        }
    }

    /** The SQL and binds of this statement. */
    public RenderedSql render() {
        SqlBuilder sql = new SqlBuilder();
        appendTo(sql);
        return sql.toSql();
    }

    /** The SQL, for debugging. */
    @Override
    public String toString() {
        return render().sql();
    }
}
