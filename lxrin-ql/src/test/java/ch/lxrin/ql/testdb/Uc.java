package ch.lxrin.ql.testdb;

import ch.lxrin.ql.annotation.Column;
import ch.lxrin.ql.annotation.Id;
import ch.lxrin.ql.annotation.ManyToMany;
import ch.lxrin.ql.annotation.ManyToOne;
import ch.lxrin.ql.annotation.OneToMany;
import ch.lxrin.ql.annotation.QlTable;
import ch.lxrin.ql.annotation.Sequence;

import java.util.Date;
import java.util.List;

@QlTable(value = Uc.NativeNames.TABLE, listener = UcListener.class)
public interface Uc {

    interface NativeNames {
        String TABLE = "uc";
        String UC_NR = "uc_nr";
        String NAME = "name";
        String ACTIVE = "active";
        String TEXT_NR = "text_nr";
        String STATUS_UID = "status_uid";
        String CREATED_AT = "created_at";
        String CHANGED_AT = "changed_at";
        String VERSION = "version";
    }

    @Id
    @Sequence
    @Column(NativeNames.UC_NR)
    Long ucNr();

    @Column(value = NativeNames.NAME, notNull = true, length = 200, unique = true)
    String name();

    @Column(value = NativeNames.ACTIVE, notNull = true)
    Boolean active();

    @Column(NativeNames.TEXT_NR)
    Long textNr();

    @Column(value = NativeNames.STATUS_UID, notNull = true)
    Long statusUid();

    @Column(value = NativeNames.CREATED_AT, insertable = false, updatable = false)
    Date createdAt();

    @Column(NativeNames.CHANGED_AT)
    Date changedAt();

    @ch.lxrin.ql.annotation.Version
    @Column(value = NativeNames.VERSION, notNull = true)
    Long version();

    @ManyToOne(column = NativeNames.TEXT_NR, references = UcText.NativeNames.TEXT_NR)
    UcText joinUcText();

    @OneToMany(mappedBy = UcRole.NativeNames.UC_NR)
    List<UcRole> joinUcRoles();

    @ManyToMany(joinTable = UcRole.NativeNames.TABLE, joinColumn = UcRole.NativeNames.UC_NR, inverseJoinColumn = UcRole.NativeNames.ROLE_NR)
    List<Role> joinRoles();

    void setKey(Long key);

    void setName(String name);

    void setActive(Boolean active);

    void setTextNr(Long textNr);

    void setStatusUid(Long statusUid);

    void setChangedAt(Date changedAt);
}
