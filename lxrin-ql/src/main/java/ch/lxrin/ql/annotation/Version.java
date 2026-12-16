package ch.lxrin.ql.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Optimistic locking: the column counts the changes of a row, so a save does not silently overwrite a newer
 * change.
 *
 * <pre>{@code
 * @Version @Column(value = NativeNames.VERSION, notNull = true)
 * Long version();
 * }</pre>
 *
 * <ul>
 * <li>An insert by the repository sets the version to 0.</li>
 * <li>An update by the repository ({@code save}, {@code saveAll}) writes
 * {@code SET .., version = version + 1 WHERE <id> = ? AND version = ?} with the loaded version. If no row matches,
 * it throws {@code QlOptimisticLockException}; the entity then carries the new version.</li>
 * <li>{@code QL.createUpdate(..)} increments the version too, without checking it.</li>
 * </ul>
 *
 * <p>At most one per table, on a {@code Long} column that is not the {@code @Id}.</p>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Version {
}
