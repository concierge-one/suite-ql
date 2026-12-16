package ch.lxrin.ql.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The entities of another table that reference this one: {@code List<UcRole> joinUcRoles()}.
 *
 * <p>In queries: {@code .joinImplicit(uc.joinUcRoles(), "r")} renders
 * {@code JOIN uc_role r ON r.uc_nr = u.uc_nr}. On an entity, the method loads the list.</p>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OneToMany {

    /** The native name of the column in the target table that references this table. */
    String mappedBy();

    /** The native name of the referenced column in this table. Empty: this table's {@link Id}. */
    String references() default "";
}
