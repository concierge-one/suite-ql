package ch.lxrin.ql.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The {@link Id} column counts up with a sequence: {@code createKey()} returns its {@code nextval}, and
 * {@code save(..)} assigns a key to a new entity that has none.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Sequence {

    /** The sequence name. Empty: {@code <table>_<column>_seq}, the name PostgreSQL gives a serial column. */
    String value() default "";
}
