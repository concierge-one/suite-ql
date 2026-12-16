package ch.lxrin.ql.query;

import java.util.ArrayList;
import java.util.List;

/** The condition implementations behind {@code QL.eq(..)} and friends. Internal. */
public final class Conditions {

    private Conditions() {}

    /** {@code a op b}. */
    public static Condition compare(Field<?> left, String operator, Field<?> right) {
        if (right instanceof Param<?> p && p.value() == null) {
            if (operator.equals(" = ")) {
                return isNull(left);
            }
            if (operator.equals(" <> ")) {
                return isNotNull(left);
            }
        }
        return sql -> sql.append(left).append(operator).append(right);
    }

    /** {@code a IS NULL}. */
    public static Condition isNull(Field<?> field) {
        return sql -> sql.append(field).append(" IS NULL");
    }

    /** {@code a IS NOT NULL}. */
    public static Condition isNotNull(Field<?> field) {
        return sql -> sql.append(field).append(" IS NOT NULL");
    }

    /** {@code a = ANY(?)}, or {@code a <> ALL(?)} when negated. */
    public static Condition in(Field<?> field, BindList<?> list, boolean negated) {
        return sql -> {
            sql.append(field).append(negated ? " <> ALL(" : " = ANY(");
            list.appendTo(sql);
            sql.append(')');
        };
    }

    /** {@code a IN (SELECT ..)}. */
    public static Condition in(Field<?> field, SubSelect subSelect, boolean negated) {
        return sql -> {
            sql.append(field).append(negated ? " NOT IN (" : " IN (");
            subSelect.appendTo(sql);
            sql.append(')');
        };
    }

    /** {@code EXISTS (SELECT ..)}. */
    public static Condition exists(SubSelect subSelect, boolean negated) {
        return sql -> {
            sql.append(negated ? "NOT EXISTS (" : "EXISTS (");
            subSelect.appendTo(sql);
            sql.append(')');
        };
    }

    /** {@code NOT (a)}. */
    public static Condition not(Condition condition) {
        if (condition == Condition.NONE) {
            return Condition.NONE;
        }
        return sql -> {
            sql.append("NOT (");
            condition.appendTo(sql);
            sql.append(')');
        };
    }

    /** Joins conditions with {@code AND}/{@code OR}; leaves out {@link Condition#NONE}. */
    public static Condition junction(String operator, List<Condition> conditions) {
        List<Condition> parts = new ArrayList<>(conditions.size());
        for (Condition c : conditions) {
            if (c == null) {
                throw new IllegalArgumentException("condition must not be null; use Condition.NONE or when(..)");
            }
            if (c != Condition.NONE) {
                parts.add(c);
            }
        }
        if (parts.isEmpty()) {
            return Condition.NONE;
        }
        if (parts.size() == 1) {
            return parts.getFirst();
        }
        return new Junction(operator, List.copyOf(parts));
    }

    private record Junction(String operator, List<Condition> parts) implements Condition {
        @Override
        public void appendTo(SqlBuilder sql) {
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) {
                    sql.append(operator);
                }
                Condition c = parts.get(i);
                boolean wrap = c instanceof Junction j && !j.operator.equals(operator);
                if (wrap) {
                    sql.append('(');
                }
                c.appendTo(sql);
                if (wrap) {
                    sql.append(')');
                }
            }
        }
    }
}
