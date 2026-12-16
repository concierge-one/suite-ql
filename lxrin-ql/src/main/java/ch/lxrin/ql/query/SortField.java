package ch.lxrin.ql.query;

/** An {@code ORDER BY} element: {@code asc(uc.name)}, {@code desc(uc.ucNr).nullsLast()}. */
public final class SortField {

    private final Field<?> field;
    private final boolean ascending;
    private final Boolean nullsFirst;

    SortField(Field<?> field, boolean ascending) {
        this(field, ascending, null);
    }

    private SortField(Field<?> field, boolean ascending, Boolean nullsFirst) {
        this.field = field;
        this.ascending = ascending;
        this.nullsFirst = nullsFirst;
    }

    /** {@code NULLS FIRST}. */
    public SortField nullsFirst() {
        return new SortField(field, ascending, true);
    }

    /** {@code NULLS LAST}. */
    public SortField nullsLast() {
        return new SortField(field, ascending, false);
    }

    void appendTo(SqlBuilder sql) {
        field.appendTo(sql);
        sql.append(ascending ? " ASC" : " DESC");
        if (nullsFirst != null) {
            sql.append(nullsFirst ? " NULLS FIRST" : " NULLS LAST");
        }
    }
}
