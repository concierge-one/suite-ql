package ch.lxrin.ql.query;

import java.util.ArrayList;
import java.util.List;

/**
 * A boolean SQL expression for {@code where(..)}, {@code having(..)} and join conditions. Created with the static
 * methods of {@code QL}: {@code and(..)}, {@code eq(..)}, {@code in(..)}, ...
 */
public interface Condition {

    /** A condition that is left out: {@code and(a, NONE)} is {@code a}; a {@code WHERE NONE} is no {@code WHERE}. */
    Condition NONE = sql -> sql.append("TRUE");

    /** Renders the condition. Internal. */
    void appendTo(SqlBuilder sql);

    /** {@code this AND other}. */
    default Condition and(Condition other) {
        return Conditions.junction(" AND ", List.of(this, other));
    }

    /** {@code this OR other}. */
    default Condition or(Condition other) {
        return Conditions.junction(" OR ", List.of(this, other));
    }

    /** {@code NOT (this)}. */
    default Condition not() {
        return Conditions.not(this);
    }

    /** Joins the conditions with {@code AND}, leaving out {@link #NONE}. */
    static Condition all(List<Condition> conditions) {
        return Conditions.junction(" AND ", new ArrayList<>(conditions));
    }
}
