package ch.lxrin.ql.testdb;

import ch.lxrin.ql.annotation.Column;
import ch.lxrin.ql.annotation.Id;
import ch.lxrin.ql.annotation.ManyToOne;
import ch.lxrin.ql.annotation.QlTable;
import ch.lxrin.ql.annotation.Sequence;

@QlTable(UcRole.NativeNames.TABLE)
public interface UcRole {

    interface NativeNames {
        String TABLE = "uc_role";
        String UC_ROLE_NR = "uc_role_nr";
        String UC_NR = "uc_nr";
        String ROLE_NR = "role_nr";
    }

    @Id
    @Sequence
    @Column(NativeNames.UC_ROLE_NR)
    Long ucRoleNr();

    @Column(value = NativeNames.UC_NR, notNull = true)
    Long ucNr();

    @Column(value = NativeNames.ROLE_NR, notNull = true)
    Long roleNr();

    @ManyToOne(column = NativeNames.ROLE_NR)
    Role joinRole();

    void setUcNr(Long ucNr);

    void setRoleNr(Long roleNr);
}
