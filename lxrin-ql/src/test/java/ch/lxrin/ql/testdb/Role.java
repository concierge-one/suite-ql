package ch.lxrin.ql.testdb;

import ch.lxrin.ql.annotation.Column;
import ch.lxrin.ql.annotation.Id;
import ch.lxrin.ql.annotation.QlTable;

/** A table whose column is named like a reserved word, and a key without sequence. */
@QlTable("role")
public interface Role {

    @Id
    @Column("role_nr")
    Long roleNr();

    @Column(value = "user", notNull = true)
    String user();

    void setKey(Long key);

    void setUser(String user);
}
