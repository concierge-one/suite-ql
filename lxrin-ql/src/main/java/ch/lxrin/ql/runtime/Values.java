package ch.lxrin.ql.runtime;

import ch.lxrin.ql.query.SqlArray;

import org.eclipse.scout.rt.platform.util.TypeCastUtility;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

/** Reads and writes JDBC values for the supported Java types. Internal. */
public final class Values {

    private static final Map<Class<?>, String> ARRAY_TYPES = Map.ofEntries(
            Map.entry(Long.class, "int8"), Map.entry(Integer.class, "int4"), Map.entry(Short.class, "int2"),
            Map.entry(String.class, "text"), Map.entry(BigDecimal.class, "numeric"), Map.entry(Double.class, "float8"),
            Map.entry(Float.class, "float4"), Map.entry(Boolean.class, "bool"), Map.entry(UUID.class, "uuid"),
            Map.entry(LocalDate.class, "date"), Map.entry(LocalDateTime.class, "timestamp"),
            Map.entry(OffsetDateTime.class, "timestamptz"), Map.entry(Instant.class, "timestamptz"),
            Map.entry(Date.class, "timestamp"));

    private Values() {}

    /** Reads column {@code index} (from 1) as the given type. */
    @SuppressWarnings("unchecked")
    public static <T> T read(ResultSet rs, int index, Class<T> type) throws SQLException {
        Object value;
        if (type == String.class) {
            value = rs.getString(index);
        }
        else if (type == Long.class) {
            long v = rs.getLong(index);
            value = rs.wasNull() ? null : v;
        }
        else if (type == Integer.class) {
            int v = rs.getInt(index);
            value = rs.wasNull() ? null : v;
        }
        else if (type == Short.class) {
            short v = rs.getShort(index);
            value = rs.wasNull() ? null : v;
        }
        else if (type == Double.class) {
            double v = rs.getDouble(index);
            value = rs.wasNull() ? null : v;
        }
        else if (type == Float.class) {
            float v = rs.getFloat(index);
            value = rs.wasNull() ? null : v;
        }
        else if (type == Boolean.class) {
            boolean v = rs.getBoolean(index);
            value = rs.wasNull() ? null : v;
        }
        else if (type == BigDecimal.class) {
            value = rs.getBigDecimal(index);
        }
        else if (type == Date.class) {
            Timestamp ts = rs.getTimestamp(index);
            value = ts == null ? null : new Date(ts.getTime());
        }
        else if (type == Instant.class) {
            Timestamp ts = rs.getTimestamp(index);
            value = ts == null ? null : ts.toInstant();
        }
        else if (type == byte[].class) {
            value = rs.getBytes(index);
        }
        else if (type == LocalDate.class || type == LocalDateTime.class || type == LocalTime.class
                || type == OffsetDateTime.class || type == UUID.class) {
            value = rs.getObject(index, type);
        }
        else {
            value = rs.getObject(index);
        }
        return (T) value;
    }

    /** Binds parameter {@code index} (from 1). */
    public static void bind(Connection connection, PreparedStatement ps, int index, Object value, Class<?> type) throws SQLException {
        if (value instanceof SqlArray array) {
            String pgType = ARRAY_TYPES.get(array.elementType());
            if (pgType == null) {
                throw new QlException("Lists of {} are not supported", array.elementType().getName());
            }
            Object[] elements = array.elements();
            if (array.elementType() == Date.class || array.elementType() == Instant.class) {
                elements = elements.clone();
                for (int i = 0; i < elements.length; i++) {
                    elements[i] = toJdbc(elements[i]);
                }
            }
            ps.setArray(index, connection.createArrayOf(pgType, elements));
            return;
        }
        if (value == null) {
            ps.setNull(index, sqlType(type));
            return;
        }
        if (value instanceof byte[] bytes) {
            ps.setBytes(index, bytes);
            return;
        }
        ps.setObject(index, toJdbc(value));
    }

    private static Object toJdbc(Object value) {
        if (value instanceof Instant instant) {
            return instant.atOffset(ZoneOffset.UTC);
        }
        if (value instanceof Date date && !(value instanceof java.sql.Date) && !(value instanceof Timestamp)) {
            return new Timestamp(date.getTime());
        }
        if (value instanceof Enum<?> e) {
            return e.name();
        }
        return value;
    }

    private static int sqlType(Class<?> type) {
        if (type == String.class) {
            return Types.VARCHAR;
        }
        if (type == Long.class) {
            return Types.BIGINT;
        }
        if (type == Integer.class) {
            return Types.INTEGER;
        }
        if (type == Short.class) {
            return Types.SMALLINT;
        }
        if (type == BigDecimal.class) {
            return Types.NUMERIC;
        }
        if (type == Double.class) {
            return Types.DOUBLE;
        }
        if (type == Float.class) {
            return Types.REAL;
        }
        if (type == Boolean.class) {
            return Types.BOOLEAN;
        }
        if (type == Date.class || type == LocalDateTime.class) {
            return Types.TIMESTAMP;
        }
        if (type == Instant.class || type == OffsetDateTime.class) {
            return Types.TIMESTAMP_WITH_TIMEZONE;
        }
        if (type == LocalDate.class) {
            return Types.DATE;
        }
        if (type == LocalTime.class) {
            return Types.TIME;
        }
        if (type == byte[].class) {
            return Types.BINARY;
        }
        return Types.OTHER;
    }

    /** Converts a value to the given type: numbers, strings, dates and booleans are converted like Scout does. */
    @SuppressWarnings("unchecked")
    public static <T> T convert(Object value, Class<T> type) {
        if (value == null || type == Object.class) {
            return (T) value;
        }
        Class<?> target = boxed(type);
        if (target.isInstance(value)) {
            return (T) value;
        }
        if (target == Instant.class && value instanceof Date d) {
            return (T) d.toInstant();
        }
        if (target == Date.class && value instanceof Instant i) {
            return (T) Date.from(i);
        }
        if (target == Date.class && value instanceof LocalDateTime l) {
            return (T) Timestamp.valueOf(l);
        }
        if (target == LocalDate.class && value instanceof Date d) {
            return (T) new java.sql.Date(d.getTime()).toLocalDate();
        }
        if (target == LocalDateTime.class && value instanceof Date d) {
            return (T) new Timestamp(d.getTime()).toLocalDateTime();
        }
        try {
            return (T) TypeCastUtility.castValue(value, target);
        }
        catch (RuntimeException e) {
            throw new QlException("Cannot convert {} ({}) to {}", value, value.getClass().getName(), type.getName(), e);
        }
    }

    /** The wrapper type of a primitive type. */
    public static Class<?> boxed(Class<?> type) {
        return type.isPrimitive() ? TypeCastUtility.getNonPrimitiveType(type) : type;
    }
}
