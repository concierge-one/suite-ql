package ch.lxrin.ql.testdb;

import ch.lxrin.ql.annotation.Column;
import ch.lxrin.ql.annotation.Id;
import ch.lxrin.ql.annotation.QlTable;
import ch.lxrin.ql.annotation.Sequence;

@QlTable(UcText.NativeNames.TABLE)
public interface UcText {

    interface NativeNames {
        String TABLE = "uc_text";
        String TEXT_NR = "text_nr";
        String TEXT = "text";
        String LANG = "lang";
    }

    @Id
    @Sequence
    @Column(NativeNames.TEXT_NR)
    Long textNr();

    @Column(value = NativeNames.TEXT, notNull = true)
    String text();

    @Column(value = NativeNames.LANG, notNull = true, length = 2)
    String lang();

    void setText(String text);

    void setLang(String lang);
}
