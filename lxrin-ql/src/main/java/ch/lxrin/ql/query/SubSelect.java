package ch.lxrin.ql.query;

import ch.lxrin.ql.model.QlEntity;

/**
 * A sub-query for {@code in(field, subSelect)}, {@code exists(subSelect)} or as a value ({@code asField(..)}):
 *
 * <pre>{@code
 * UcRole_ r = new UcRole_("r");
 * .where(exists(QL.subselect(r, (s, b2) -> s.select(r.ucNr).where(eq(r.ucNr, uc.ucNr)))))
 * }</pre>
 */
public final class SubSelect extends AbstractSelect<SubSelect> {

    /** Use {@code QL.subselect(..)}. */
    public SubSelect(QlEntity<?> from, Binds binds) {
        super(from, binds);
    }

    /** Selects fields. */
    public SubSelect select(Field<?>... fields) {
        for (Field<?> f : fields) {
            selections.add(new Selection(f, null));
        }
        return this;
    }

    /** The sub-query as a scalar value: {@code (SELECT ..)}. */
    public <T> Field<T> asField(Class<T> type) {
        return new Expression<>(type, sql -> {
            sql.append('(');
            appendTo(sql);
            sql.append(')');
        });
    }
}
