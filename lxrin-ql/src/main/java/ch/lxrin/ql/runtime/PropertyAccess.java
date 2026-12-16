package ch.lxrin.ql.runtime;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Writes bean properties through their setters ({@code name} → {@code setName(..)}); cached per class. Internal. */
public final class PropertyAccess {

    private static final ConcurrentHashMap<Class<?>, Map<String, Method>> SETTERS = new ConcurrentHashMap<>();

    private PropertyAccess() {}

    /** Sets the property, converting the value to the setter's parameter type. */
    public static void set(Object bean, String property, Object value) {
        Method setter = setter(bean.getClass(), property);
        try {
            setter.invoke(bean, Values.convert(value, setter.getParameterTypes()[0]));
        }
        catch (ReflectiveOperationException e) {
            throw new QlException("Cannot set {}.{}", bean.getClass().getName(), property, e);
        }
    }

    /** Fails if the class has no setter for the property. */
    public static void requireWritable(Class<?> type, String property) {
        setter(type, property);
    }

    private static Method setter(Class<?> type, String property) {
        Method m = SETTERS.computeIfAbsent(type, PropertyAccess::scan).get(property);
        if (m == null) {
            throw new QlException("{} has no setter for property '{}'", type.getName(), property);
        }
        return m;
    }

    private static Map<String, Method> scan(Class<?> type) {
        Map<String, Method> result = new ConcurrentHashMap<>();
        for (Method m : type.getMethods()) {
            String name = m.getName();
            if (name.length() > 3 && name.startsWith("set") && m.getParameterCount() == 1) {
                String property = Character.toLowerCase(name.charAt(3)) + name.substring(4);
                result.putIfAbsent(property, m);
                result.putIfAbsent(name.substring(3), m); // Scout constants may keep the upper-case first letter
            }
        }
        return result;
    }
}
