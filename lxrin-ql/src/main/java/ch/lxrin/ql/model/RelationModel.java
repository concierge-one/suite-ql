package ch.lxrin.ql.model;

/**
 * The metadata of a relation. Empty column names stand for the {@code @Id} column of the respective table.
 *
 * @param index             position of the relation in its entity
 * @param name              the method name, e.g. {@code joinUcText}
 * @param kind              the relation kind
 * @param target            the target definition interface
 * @param localColumn       the column of this table (foreign key for to-one relations, referenced column otherwise)
 * @param targetColumn      the column of the target table (referenced column for to-one, {@code mappedBy} for one-to-many)
 * @param joinTable         the join table of a many-to-many relation
 * @param joinColumn        the join table's column that references this table
 * @param inverseJoinColumn the join table's column that references the target table
 */
public record RelationModel(int index, String name, RelationKind kind, Class<?> target, String localColumn, String targetColumn,
                            String joinTable, String joinColumn, String inverseJoinColumn) {

    /** The native name of this table's column used by the relation. */
    public String localColumn(EntityModel<?> owner) {
        return localColumn.isEmpty() ? owner.requireId().nativeName() : localColumn;
    }

    /** The native name of the target table's column used by the relation. */
    public String targetColumn() {
        return targetColumn.isEmpty() ? targetModel().requireId().nativeName() : targetColumn;
    }

    /** The model of the target entity. */
    public EntityModel<?> targetModel() {
        return EntityModels.of(target);
    }
}
