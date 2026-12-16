package ch.lxrin.ql.model;

/** The kind of a relation declared on an entity. */
public enum RelationKind {
    /** {@code @ManyToOne} */
    MANY_TO_ONE,
    /** {@code @OneToOne} */
    ONE_TO_ONE,
    /** {@code @OneToMany} */
    ONE_TO_MANY,
    /** {@code @ManyToMany} */
    MANY_TO_MANY;

    /** Whether the relation yields one entity rather than a list. */
    public boolean isSingle() {
        return this == MANY_TO_ONE || this == ONE_TO_ONE;
    }
}
