package ch.lxrin.ql.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A one-to-one reference to another entity: {@code UcText joinUcText()}. The target is the return type.
 *
 * <p>In queries: {@code .joinImplicit(uc.joinUcText(), "t")} renders
 * {@code JOIN uc_text t ON t.text_nr = u.text_nr}. On an entity, the method loads the target.</p>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OneToOne {

    /** The native name of the foreign key column in this table; it must be declared with {@link Column}. */
    String column();

    /** The native name of the referenced column in the target table. Empty: the target's {@link Id}. */
    String references() default "";
}
