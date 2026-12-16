package ch.lxrin.ql.query;

import ch.lxrin.ql.model.QlEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Builds SQL text and collects the bind values. Internal: used by the statements while rendering. */
public final class SqlBuilder {

    private static final Pattern SIMPLE_IDENTIFIER = Pattern.compile("[a-z_][a-z0-9_$]*");
    private static final Set<String> RESERVED = Set.of(
            "all", "analyse", "analyze", "and", "any", "array", "as", "asc", "asymmetric", "authorization", "binary", "both",
            "case", "cast", "check", "collate", "collation", "column", "concurrently", "constraint", "create", "cross",
            "current_catalog", "current_date", "current_role", "current_schema", "current_time", "current_timestamp",
            "current_user", "default", "deferrable", "desc", "distinct", "do", "else", "end", "except", "false", "fetch", "for",
            "foreign", "freeze", "from", "full", "grant", "group", "having", "ilike", "in", "initially", "inner", "intersect",
            "into", "is", "isnull", "join", "lateral", "leading", "left", "like", "limit", "localtime", "localtimestamp",
            "natural", "not", "notnull", "null", "offset", "on", "only", "or", "order", "outer", "overlaps", "placing",
            "primary", "references", "returning", "right", "select", "session_user", "similar", "some", "symmetric",
            "system_user", "table", "tablesample", "then", "to", "trailing", "true", "union", "unique", "user", "using",
            "variadic", "verbose", "when", "where", "window", "with");

    private final StringBuilder sql = new StringBuilder(256);
    private final List<Object> values = new ArrayList<>();
    private final List<Class<?>> types = new ArrayList<>();
    private final Set<QlEntity<?>> referenced = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean qualifyColumns = true;

    /** Appends SQL text. */
    public SqlBuilder append(String text) {
        sql.append(text);
        return this;
    }

    /** Appends a character. */
    public SqlBuilder append(char c) {
        sql.append(c);
        return this;
    }

    /** Appends a field. */
    public SqlBuilder append(Field<?> field) {
        field.appendTo(this);
        return this;
    }

    /** Appends a condition. */
    public SqlBuilder append(Condition condition) {
        condition.appendTo(this);
        return this;
    }

    /** Appends fields separated by commas. */
    public SqlBuilder appendList(List<? extends Field<?>> fields) {
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            fields.get(i).appendTo(this);
        }
        return this;
    }

    /** Appends an identifier, quoted when it is not a plain lower-case name or a reserved word. */
    public SqlBuilder appendIdentifier(String name) {
        sql.append(quote(name));
        return this;
    }

    /** Appends {@code schema.table} or {@code table}. */
    public SqlBuilder appendTable(String schema, String table) {
        if (schema != null && !schema.isEmpty()) {
            appendIdentifier(schema).append('.');
        }
        return appendIdentifier(table);
    }

    /** Appends {@code alias.column}, or only {@code column} in an unqualified section. */
    public SqlBuilder appendColumn(QlEntity<?> entity, String column) {
        referenced.add(entity);
        if (qualifyColumns) {
            appendIdentifier(entity.getAlias()).append('.');
        }
        return appendIdentifier(column);
    }

    /** Appends a bind placeholder. */
    public SqlBuilder appendBind(Object value, Class<?> type) {
        sql.append('?');
        values.add(value);
        types.add(type);
        return this;
    }

    /** Renders column names without alias while the action runs (the target columns of {@code SET}). */
    public void unqualified(Runnable action) {
        boolean before = qualifyColumns;
        qualifyColumns = false;
        try {
            action.run();
        }
        finally {
            qualifyColumns = before;
        }
    }

    /** The tables whose columns were rendered so far. */
    public Set<QlEntity<?>> referencedEntities() {
        return referenced;
    }

    /** Returns the SQL and its binds. */
    public RenderedSql toSql() {
        return new RenderedSql(sql.toString(), Collections.unmodifiableList(new ArrayList<>(values)), List.copyOf(types));
    }

    @Override
    public String toString() {
        return sql.toString();
    }

    /** Quotes the identifier if needed. */
    public static String quote(String name) {
        if (SIMPLE_IDENTIFIER.matcher(name).matches() && !RESERVED.contains(name)) {
            return name;
        }
        return '"' + name.replace("\"", "\"\"") + '"';
    }

    /** Checks an alias or other identifier given by the caller. */
    public static String requireIdentifier(String name, String what) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(what + " must not be empty");
        }
        return name;
    }
}
