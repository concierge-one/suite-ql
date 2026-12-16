package ch.lxrin.ql.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares a column: the method's return type is the column's Java type, e.g. {@code String name()} or
 * {@code Long nr()}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Column {

    /** The native column name, usually a constant of {@code NativeNames}. Empty: the method name in snake_case. */
    String value() default "";

    /** {@code NOT NULL}: saving an entity whose value was set to {@code null} fails before any SQL is sent. */
    boolean notNull() default false;

    /** Maximum length of a {@code String} value; 0 means unlimited. Checked before saving. */
    int length() default 0;

    /** Whether the column is written by {@code INSERT}s of the repository. */
    boolean insertable() default true;

    /** Whether the column is written by {@code UPDATE}s of the repository. */
    boolean updatable() default true;
}
