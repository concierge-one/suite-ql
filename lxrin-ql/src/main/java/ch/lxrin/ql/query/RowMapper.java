package ch.lxrin.ql.query;

/**
 * Maps a result row to your own type: {@code list(row -> new Triple<>(row.get(uc.ucNr), row.get(uc.name), row.get(t.text)))}.
 *
 * @param <R> the result type
 */
@FunctionalInterface
public interface RowMapper<R> {

    /** Maps the row. */
    R map(QlRow row);
}
