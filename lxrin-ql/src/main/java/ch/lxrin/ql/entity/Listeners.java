package ch.lxrin.ql.entity;

import ch.lxrin.ql.model.EntityModel;
import ch.lxrin.ql.runtime.QlContexts;

/** Finds the listener of an entity. Internal. */
public final class Listeners {

    private Listeners() {}

    /** The listener configured on the entity, or a listener that does nothing. */
    @SuppressWarnings("unchecked")
    public static <E> QlEntityListener<E> of(EntityModel<E> model) {
        Class<? extends QlEntityListener<?>> type = model.listener();
        if (type == QlEntityListener.None.class) {
            return (QlEntityListener<E>) (QlEntityListener<?>) QlEntityListener.None.INSTANCE;
        }
        return (QlEntityListener<E>) QlContexts.current().instance(type);
    }
}
