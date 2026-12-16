package ch.lxrin.ql.query;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The bind values of a statement. Every value is sent as JDBC parameter, never written into the SQL.
 *
 * <p>In the statement's lambda, {@code b} is a {@code Binds}:</p>
 * <pre>{@code
 * QL.createContribution(String.class, uc, (c, b) -> c
 *         .select(uc.name)
 *         .where(eq(uc.ucNr, b.setLong(nr))))
 *         .uniqueResult();
 * }</pre>
 *
 * <p>Binds can also be prepared outside and passed in; named values are read with {@link #get(String)}:</p>
 * <pre>{@code
 * Binds binds = new Binds();
 * binds.setLong("nr", 5L);
 * QL.createUpdate(uc, binds, (c, b) -> c
 *         .set(uc.name, b.setString("Neu"))
 *         .where(eq(uc.ucNr, b.get("nr"))))
 *         .execute();
 * }</pre>
 */
public class Binds {

    private final Map<String, Param<?>> named = new HashMap<>();

    /** Creates empty binds. */
    public Binds() {
    }

    /** A {@code String} bind. */
    public Param<String> setString(String value) {
        return set(value, String.class);
    }

    /** A {@code Long} bind. */
    public Param<Long> setLong(Long value) {
        return set(value, Long.class);
    }

    /** An {@code Integer} bind. */
    public Param<Integer> setInteger(Integer value) {
        return set(value, Integer.class);
    }

    /** A {@code Short} bind. */
    public Param<Short> setShort(Short value) {
        return set(value, Short.class);
    }

    /** A {@code BigDecimal} bind. */
    public Param<BigDecimal> setBigDecimal(BigDecimal value) {
        return set(value, BigDecimal.class);
    }

    /** A {@code Double} bind. */
    public Param<Double> setDouble(Double value) {
        return set(value, Double.class);
    }

    /** A {@code Boolean} bind. */
    public Param<Boolean> setBoolean(Boolean value) {
        return set(value, Boolean.class);
    }

    /** A {@code java.util.Date} bind, as used by Scout's date fields; sent as {@code timestamp}. */
    public Param<Date> setDate(Date value) {
        return set(value, Date.class);
    }

    /** A {@code LocalDate} bind. */
    public Param<LocalDate> setLocalDate(LocalDate value) {
        return set(value, LocalDate.class);
    }

    /** A {@code LocalDateTime} bind. */
    public Param<LocalDateTime> setLocalDateTime(LocalDateTime value) {
        return set(value, LocalDateTime.class);
    }

    /** A {@code LocalTime} bind. */
    public Param<LocalTime> setLocalTime(LocalTime value) {
        return set(value, LocalTime.class);
    }

    /** An {@code OffsetDateTime} bind. */
    public Param<OffsetDateTime> setOffsetDateTime(OffsetDateTime value) {
        return set(value, OffsetDateTime.class);
    }

    /** An {@code Instant} bind, sent as {@code timestamptz}. */
    public Param<Instant> setInstant(Instant value) {
        return set(value, Instant.class);
    }

    /** A {@code UUID} bind. */
    public Param<UUID> setUuid(UUID value) {
        return set(value, UUID.class);
    }

    /** A {@code bytea} bind. */
    public Param<byte[]> setBytes(byte[] value) {
        return set(value, byte[].class);
    }

    /** A bind of any supported type. */
    public <T> Param<T> set(T value, Class<T> type) {
        return new Param<>(value, type);
    }

    /** A bind with the type of the given field: {@code b.setLike(uc.name, "x")}. */
    public <T> Param<T> setLike(Field<T> like, T value) {
        return new Param<>(value, like.type());
    }

    /** A list of {@code Long}s for {@code in(..)}. */
    public BindList<Long> setLongList(Collection<Long> values) {
        return setList(values, Long.class);
    }

    /** A list of {@code String}s for {@code in(..)}. */
    public BindList<String> setStringList(Collection<String> values) {
        return setList(values, String.class);
    }

    /** A list of {@code Integer}s for {@code in(..)}. */
    public BindList<Integer> setIntegerList(Collection<Integer> values) {
        return setList(values, Integer.class);
    }

    /** A list of {@code UUID}s for {@code in(..)}. */
    public BindList<UUID> setUuidList(Collection<UUID> values) {
        return setList(values, UUID.class);
    }

    /** A list of any supported type for {@code in(..)}. */
    public <T> BindList<T> setList(Collection<? extends T> values, Class<T> type) {
        if (values == null) {
            throw new IllegalArgumentException("list must not be null");
        }
        return new BindList<>(List.copyOf(values), type);
    }

    // ---- named binds ----

    /** Stores a named {@code String}. */
    public Binds setString(String name, String value) {
        return put(name, setString(value));
    }

    /** Stores a named {@code Long}. */
    public Binds setLong(String name, Long value) {
        return put(name, setLong(value));
    }

    /** Stores a named {@code Integer}. */
    public Binds setInteger(String name, Integer value) {
        return put(name, setInteger(value));
    }

    /** Stores a named {@code BigDecimal}. */
    public Binds setBigDecimal(String name, BigDecimal value) {
        return put(name, setBigDecimal(value));
    }

    /** Stores a named {@code Boolean}. */
    public Binds setBoolean(String name, Boolean value) {
        return put(name, setBoolean(value));
    }

    /** Stores a named {@code java.util.Date}. */
    public Binds setDate(String name, Date value) {
        return put(name, setDate(value));
    }

    /** Stores a named {@code LocalDate}. */
    public Binds setLocalDate(String name, LocalDate value) {
        return put(name, setLocalDate(value));
    }

    /** Stores a named {@code UUID}. */
    public Binds setUuid(String name, UUID value) {
        return put(name, setUuid(value));
    }

    /** Stores a named value of any supported type. */
    public <T> Binds set(String name, T value, Class<T> type) {
        return put(name, set(value, type));
    }

    /** Whether a named value exists. */
    public boolean contains(String name) {
        return named.containsKey(name);
    }

    /** Reads a named value as bind: {@code eq(uc.ucNr, b.get("nr"))}. */
    @SuppressWarnings("unchecked")
    public <T> Param<T> get(String name) {
        Param<?> p = named.get(name);
        if (p == null) {
            throw new IllegalArgumentException("No bind named '" + name + "'; known: " + named.keySet());
        }
        return (Param<T>) p;
    }

    /** Reads a named {@code Long}. */
    public Param<Long> getLong(String name) {
        return typed(name, Long.class);
    }

    /** Reads a named {@code String}. */
    public Param<String> getString(String name) {
        return typed(name, String.class);
    }

    private <T> Param<T> typed(String name, Class<T> type) {
        Param<T> p = get(name);
        if (p.type() != type) {
            throw new IllegalArgumentException("Bind '" + name + "' is a " + p.type().getSimpleName() + ", not a " + type.getSimpleName());
        }
        return p;
    }

    private Binds put(String name, Param<?> param) {
        named.put(SqlBuilder.requireIdentifier(name, "bind name"), param);
        return this;
    }
}
