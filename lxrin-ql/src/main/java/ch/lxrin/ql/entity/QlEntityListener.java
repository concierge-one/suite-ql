package ch.lxrin.ql.entity;

import ch.lxrin.ql.query.Delete;
import ch.lxrin.ql.query.Update;

import org.eclipse.scout.rt.platform.ApplicationScoped;

/**
 * Runs before and after every write of an entity, before the SQL is built. Configured on the definition with
 * {@code @QlTable(value = "uc", listener = UcListener.class)}, independent of any repository:
 *
 * <pre>{@code
 * public class UcListener implements QlEntityListener<Uc> {
 *
 *     @Override
 *     public void beforeInsert(Uc uc) {
 *         if (uc.statusUid() == null) {
 *             uc.setStatusUid(StatusCodeType.ActiveCode.ID);
 *         }
 *     }
 *
 *     @Override
 *     public void beforeUpdateStatement(Update<Uc> update) {
 *         update.set(update.table().column("changed_at"), ...);
 *     }
 * }
 * }</pre>
 *
 * <p>Listeners are Scout beans ({@code @ApplicationScoped}): {@code @Replace} and {@code @Order} work as usual.</p>
 *
 * @param <E> the definition interface
 */
@ApplicationScoped
public interface QlEntityListener<E> {

    /** Before a new entity is inserted by a repository; may change the entity. */
    default void beforeInsert(E entity) {
    }

    /** After a new entity was inserted. */
    default void afterInsert(E entity) {
    }

    /** Before a changed entity is updated by a repository; may change the entity. */
    default void beforeUpdate(E entity) {
    }

    /** After an entity was updated. */
    default void afterUpdate(E entity) {
    }

    /** Before an entity is deleted by a repository. */
    default void beforeDelete(E entity) {
    }

    /** After an entity was deleted. */
    default void afterDelete(E entity) {
    }

    /** Before {@code QL.createUpdate(..)} runs; may add {@code set(..)}s or conditions. */
    default void beforeUpdateStatement(Update<E> update) {
    }

    /** After {@code QL.createUpdate(..)} ran. */
    default void afterUpdateStatement(Update<E> update, int rows) {
    }

    /** Before {@code QL.createDelete(..)} runs; may add conditions or veto by throwing. */
    default void beforeDeleteStatement(Delete<E> delete) {
    }

    /** After {@code QL.createDelete(..)} ran. */
    default void afterDeleteStatement(Delete<E> delete, int rows) {
    }

    /** The default of {@code @QlTable(listener)}: no listener. */
    final class None implements QlEntityListener<Object> {
        /** The shared instance. */
        public static final None INSTANCE = new None();

        private None() {
        }
    }
}
