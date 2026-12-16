package ch.lxrin.ql.testdb;

import org.eclipse.scout.rt.shared.data.basic.table.AbstractTableRowData;
import org.eclipse.scout.rt.shared.data.page.AbstractTablePageData;

import java.util.Date;

/** Written like the Scout SDK generates a TablePageData. */
public class UcTablePageData extends AbstractTablePageData {

    private static final long serialVersionUID = 1L;

    @Override
    public UcTableRowData addRow() {
        return (UcTableRowData) super.addRow();
    }

    @Override
    public UcTableRowData addRow(int rowState) {
        return (UcTableRowData) super.addRow(rowState);
    }

    @Override
    public UcTableRowData createRow() {
        return new UcTableRowData();
    }

    @Override
    public Class<? extends AbstractTableRowData> getRowType() {
        return UcTableRowData.class;
    }

    @Override
    public UcTableRowData rowAt(int index) {
        return (UcTableRowData) super.rowAt(index);
    }

    public static class UcTableRowData extends AbstractTableRowData {
        private static final long serialVersionUID = 1L;
        public static final String ucNr = "ucNr";
        public static final String name = "name";
        public static final String text = "text";
        public static final String createdAt = "createdAt";
        public static final String roleCount = "roleCount";
        private Long m_ucNr;
        private String m_name;
        private String m_text;
        private Date m_createdAt;
        private Integer m_roleCount;

        public Long getUcNr() {
            return m_ucNr;
        }

        public void setUcNr(Long newUcNr) {
            m_ucNr = newUcNr;
        }

        public String getName() {
            return m_name;
        }

        public void setName(String newName) {
            m_name = newName;
        }

        public String getText() {
            return m_text;
        }

        public void setText(String newText) {
            m_text = newText;
        }

        public Date getCreatedAt() {
            return m_createdAt;
        }

        public void setCreatedAt(Date newCreatedAt) {
            m_createdAt = newCreatedAt;
        }

        public Integer getRoleCount() {
            return m_roleCount;
        }

        public void setRoleCount(Integer newRoleCount) {
            m_roleCount = newRoleCount;
        }
    }
}
