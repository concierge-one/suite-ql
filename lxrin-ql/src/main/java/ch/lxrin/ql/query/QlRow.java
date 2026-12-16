package ch.lxrin.ql.query;

import ch.lxrin.ql.runtime.Values;

import java.util.Arrays;
import java.util.List;

/** A result row: {@code row.get(uc.name)}. Passed to the mapper of {@code list(row -> ..)}. */
public final class QlRow {

    private final List<Field<?>> fields;
    private final Object[] values;

    QlRow(List<Field<?>> fields, Object[] values) {
        this.fields = fields;
        this.values = values;
    }

    /** The value of a selected field. */
    @SuppressWarnings("unchecked")
    public <T> T get(Field<T> field) {
        for (int i = 0; i < fields.size(); i++) {
            if (fields.get(i) == field) {
                return (T) values[i];
            }
        }
        throw new IllegalArgumentException(field + " is not part of the select list");
    }

    /** The value at the given position (from 0). */
    public Object get(int index) {
        return values[index];
    }

    /** The value at the given position (from 0), converted to the type. */
    public <T> T get(int index, Class<T> type) {
        return Values.convert(values[index], type);
    }

    /** The number of values. */
    public int size() {
        return values.length;
    }

    /** A copy of the values. */
    public Object[] toArray() {
        return values.clone();
    }

    @Override
    public String toString() {
        return Arrays.toString(values);
    }
}
