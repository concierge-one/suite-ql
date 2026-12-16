package ch.lxrin.ql.repository;

import ch.lxrin.ql.entity.Entities;
import ch.lxrin.ql.model.EntityModel;
import ch.lxrin.ql.model.EntityModels;
import ch.lxrin.ql.model.QlEntity;

import org.eclipse.scout.rt.platform.ApplicationScoped;
import org.eclipse.scout.rt.platform.util.TypeCastUtility;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * The repository of an entity: one per definition, a Scout bean.
 *
 * <pre>{@code
 * public class UcRepository extends AbstractQlRepository<Uc, Long> {
 * }
 *
 * UcRepository repo = BEANS.get(UcRepository.class);
 * Uc uc = repo.createEntity();
 * uc.setUcNr(repo.createKey());   // optional: save(..) takes a key from the sequence if none is set
 * uc.setName("Test");
 * repo.save(uc);
 * Uc loaded = repo.findByKey(1L);
 * repo.saveAll(list);
 * repo.delete(uc);
 * }</pre>
 *
 * <p>Inserts and updates run the entity's {@code QlEntityListener}. {@code save(..)} of a new entity reads back
 * all columns ({@code RETURNING}), so database defaults are visible afterwards; {@code saveAll(..)} sends JDBC
 * batches and does not read them back.</p>
 *
 * @param <E> the definition interface, e.g. {@code Uc}
 * @param <K> the type of the {@code @Id} column, e.g. {@code Long}
 */
@ApplicationScoped
public abstract class AbstractQlRepository<E, K> {

    private final EntityModel<E> model;

    /** Reads the entity type from {@link #getConfiguredEntity()}. */
    protected AbstractQlRepository() {
        this.model = EntityModels.of(getConfiguredEntity());
    }

    /** The definition interface; by default the first type argument of the subclass. */
    @SuppressWarnings("unchecked")
    protected Class<E> getConfiguredEntity() {
        return TypeCastUtility.getGenericsParameterClass(getClass(), AbstractQlRepository.class, 0);
    }

    /** The entity's metadata. */
    public EntityModel<E> getModel() {
        return model;
    }

    /** A query model of the entity with the given alias: {@code Uc_ uc = repo.alias("u")}. */
    @SuppressWarnings("unchecked")
    public <Q extends QlEntity<E>> Q alias(String alias) {
        return (Q) model.alias(alias);
    }

    /** A new, empty entity; {@link #save(Object)} inserts it. */
    public E createEntity() {
        return Entities.create(model);
    }

    /** The next key from the {@code @Sequence} of the {@code @Id} column. */
    @SuppressWarnings("unchecked")
    public K createKey() {
        return (K) Entities.nextKey(model);
    }

    /** The next {@code count} keys from the sequence, in one round trip. */
    @SuppressWarnings("unchecked")
    public List<K> createKeys(int count) {
        return (List<K>) (List<?>) Entities.nextKeys(model, count);
    }

    /** Inserts a new entity (taking a key from the sequence if it has none) or updates the changed columns of a loaded one. */
    public E save(E entity) {
        return Entities.save(entity);
    }

    /** Saves all entities in JDBC batches. */
    public List<E> saveAll(Collection<? extends E> entities) {
        return Entities.saveAll(entities);
    }

    /** The entity with the key, or {@code null}. */
    public E findByKey(K key) {
        return Entities.findByKey(model, key);
    }

    /** The entity with the key, if it exists. */
    public Optional<E> optByKey(K key) {
        return Optional.ofNullable(findByKey(key));
    }

    /** The entities with the keys ({@code = ANY(?)}). */
    public List<E> findByKeys(Collection<K> keys) {
        return Entities.findByKeys(model, keys);
    }

    /** All entities, ordered by key. */
    public List<E> findAll() {
        return Entities.findAll(model);
    }

    /** Whether an entity with the key exists. */
    public boolean existsByKey(K key) {
        return Entities.existsByKey(model, key);
    }

    /** Deletes the entity; returns whether a row was deleted. */
    public boolean delete(E entity) {
        return Entities.delete(entity);
    }

    /** Deletes the entities. */
    public void deleteAll(Collection<? extends E> entities) {
        for (E e : entities) {
            Entities.delete(e);
        }
    }

    /** Loads and deletes the entity with the key, running the listener; returns whether it existed. */
    public boolean deleteByKey(K key) {
        E entity = findByKey(key);
        return entity != null && Entities.delete(entity);
    }
}
