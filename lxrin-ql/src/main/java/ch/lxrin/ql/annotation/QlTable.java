package ch.lxrin.ql.annotation;

import ch.lxrin.ql.entity.QlEntityListener;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an interface as the definition of a database table.
 *
 * <pre>{@code
 * @QlTable(value = Uc.NativeNames.TABLE, listener = UcListener.class)
 * public interface Uc {
 *
 *     interface NativeNames {
 *         String TABLE = "uc";
 *         String UC_NR = "uc_nr";
 *         String NAME  = "name";
 *     }
 *
 *     @Id @Sequence @Column(NativeNames.UC_NR)
 *     Long ucNr();
 *
 *     @Column(value = NativeNames.NAME, notNull = true, length = 200)
 *     String name();
 *
 *     void setUcNr(Long ucNr);
 *     void setName(String name);
 * }
 * }</pre>
 *
 * <p>The annotation processor ({@code lxrin-ql-processor}) generates {@code Uc_}, the query model
 * ({@code new Uc_("u")}), and the entity implementation that {@code createEntity()} of a repository returns.</p>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface QlTable {

    /** The native table name. */
    String value();

    /** The schema; empty uses the connection's search path. */
    String schema() default "";

    /**
     * The listener whose {@code before*}/{@code after*} methods run for every write of this entity: in
     * repositories and in {@code QL.createUpdate(..)}/{@code QL.createDelete(..)}.
     */
    Class<? extends QlEntityListener<?>> listener() default QlEntityListener.None.class;
}
