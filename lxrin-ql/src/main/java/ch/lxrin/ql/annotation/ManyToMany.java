package ch.lxrin.ql.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Entities linked through a join table: {@code List<Role> joinRoles()}.
 *
 * <p>In queries: {@code .joinImplicit(uc.joinRoles(), "r")} renders
 * {@code JOIN uc_role_link r_link ON r_link.uc_nr = u.uc_nr JOIN role r ON r.role_nr = r_link.role_nr}.</p>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface ManyToMany {

    /** The native name of the join table. */
    String joinTable();

    /** The column of the join table that references this table. */
    String joinColumn();

    /** The column of the join table that references the target table. */
    String inverseJoinColumn();

    /** The referenced column in this table. Empty: this table's {@link Id}. */
    String references() default "";

    /** The referenced column in the target table. Empty: the target's {@link Id}. */
    String inverseReferences() default "";
}
