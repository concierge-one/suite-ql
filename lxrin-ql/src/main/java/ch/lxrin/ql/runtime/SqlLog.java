package ch.lxrin.ql.runtime;

import ch.lxrin.ql.query.SqlArray;

import java.time.temporal.Temporal;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/** Formats SQL for the log. Internal. */
public final class SqlLog {

    private SqlLog() {}

    /** Writes the bind values into the SQL in place of the {@code ?} placeholders. */
    public static String inline(String sql, List<Object> binds) {
        StringBuilder sb = new StringBuilder(sql.length() + binds.size() * 8);
        int bind = 0;
        boolean inString = false;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (c == '\'') {
                inString = !inString;
            }
            if (c == '?' && !inString && bind < binds.size()) {
                sb.append(literal(binds.get(bind++)));
            }
            else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    static String literal(Object value) {
        if (value == null) {
            return "NULL";
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof SqlArray array) {
            StringBuilder sb = new StringBuilder("ARRAY[");
            for (int i = 0; i < array.elements().length; i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(literal(array.elements()[i]));
            }
            return sb.append(']').toString();
        }
        if (value instanceof byte[] bytes) {
            return "'\\x" + HexFormat.of().formatHex(bytes, 0, Math.min(bytes.length, 32)) + (bytes.length > 32 ? "..." : "") + "'";
        }
        if (value instanceof Date date) {
            return "'" + new java.sql.Timestamp(date.getTime()) + "'";
        }
        if (value instanceof Temporal || value instanceof UUID || value instanceof CharSequence || value instanceof Enum<?>) {
            return "'" + value.toString().replace("'", "''") + "'";
        }
        return "'" + value.toString().replace("'", "''") + "'";
    }
}
