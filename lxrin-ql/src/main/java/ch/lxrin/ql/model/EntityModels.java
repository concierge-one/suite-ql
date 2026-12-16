package ch.lxrin.ql.model;

import ch.lxrin.ql.annotation.QlTable;
import ch.lxrin.ql.runtime.QlException;

import java.util.concurrent.ConcurrentHashMap;

/** Finds the generated {@link EntityModel} of a definition interface ({@code Uc} → {@code Uc_.MODEL}). */
public final class EntityModels {

    private static final ConcurrentHashMap<Class<?>, EntityModel<?>> MODELS = new ConcurrentHashMap<>();

    private EntityModels() {}

    /** Returns the model of the definition interface. */
    @SuppressWarnings("unchecked")
    public static <E> EntityModel<E> of(Class<E> type) {
        EntityModel<?> model = MODELS.get(type);
        if (model == null) {
            model = load(type);
            MODELS.putIfAbsent(type, model);
        }
        return (EntityModel<E>) model;
    }

    /** Whether the type is a definition interface annotated with {@link QlTable}. */
    public static boolean isEntity(Class<?> type) {
        return type.isInterface() && type.isAnnotationPresent(QlTable.class);
    }

    /** The binary name of the generated query model: {@code a.b.Uc} → {@code a.b.Uc_}, {@code a.b.Outer.Uc} → {@code a.b.Outer_Uc_}. */
    public static String generatedName(Class<?> type) {
        String pkg = type.getPackageName();
        String simple = type.getName().substring(pkg.isEmpty() ? 0 : pkg.length() + 1).replace('$', '_');
        return (pkg.isEmpty() ? "" : pkg + ".") + simple + "_";
    }

    private static EntityModel<?> load(Class<?> type) {
        if (!isEntity(type)) {
            throw new QlException("{} is not an interface annotated with @QlTable", type.getName());
        }
        String name = generatedName(type);
        try {
            Class<?> generated = Class.forName(name, true, type.getClassLoader());
            return (EntityModel<?>) generated.getField("MODEL").get(null);
        }
        catch (ClassNotFoundException e) {
            throw new QlException("{} was not generated. Add lxrin-ql-processor as annotation processor.", name);
        }
        catch (ReflectiveOperationException e) {
            throw new QlException("Cannot read {}.MODEL", name, e);
        }
    }
}
