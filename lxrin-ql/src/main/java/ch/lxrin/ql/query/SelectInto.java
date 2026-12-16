package ch.lxrin.ql.query;

import ch.lxrin.ql.model.QlEntity;
import ch.lxrin.ql.runtime.PropertyAccess;
import ch.lxrin.ql.runtime.QlException;
import ch.lxrin.ql.runtime.QlExecutor;
import ch.lxrin.ql.runtime.Values;

import org.eclipse.scout.rt.shared.data.basic.table.AbstractTableRowData;
import org.eclipse.scout.rt.shared.data.form.fields.tablefield.AbstractTableFieldBeanData;
import org.eclipse.scout.rt.shared.data.page.AbstractTablePageData;

import java.util.List;

/**
 * A {@code SELECT} into an Eclipse Scout table data ({@code AbstractTableFieldBeanData}, e.g. a {@code TablePageData}
 * or the table of a form data). Every selected field names the row property it goes to, with the constants the
 * Scout SDK generates in the row data:
 *
 * <pre>{@code
 * Uc_ uc = new Uc_("u");
 * UcTablePageData pageData = QL.selectInto(UcTablePageData.class, uc, (c, b) -> c
 *         .select(uc.ucNr, UcTableRowData.ucNr)
 *         .select(uc.name, UcTableRowData.name)
 *         .where(eq(uc.active, b.setBoolean(true))))
 *         .into(new UcTablePageData());
 * }</pre>
 *
 * <p>For a {@code AbstractTablePageData} with a {@code maxRowCount} (set by the Scout client), at most that many rows
 * are loaded and {@code limitedResult} is set if there were more.</p>
 *
 * @param <D> the table data type
 */
public final class SelectInto<D extends AbstractTableFieldBeanData> extends AbstractSelect<SelectInto<D>> {

    private final Class<D> type;

    /** Use {@code QL.selectInto(..)}. */
    public SelectInto(Class<D> type, QlEntity<?> from, Binds binds) {
        super(from, binds);
        this.type = type;
    }

    /** Selects a field into a row property: {@code select(uc.name, UcTableRowData.name)}. */
    public SelectInto<D> select(Field<?> field, String rowProperty) {
        if (rowProperty == null || rowProperty.isEmpty()) {
            throw new IllegalArgumentException("rowProperty must not be empty");
        }
        selections.add(new Selection(field, rowProperty));
        return this;
    }

    /** Adds the result rows to a new {@code D} and returns it. */
    public D into() {
        try {
            return into(type.getDeclaredConstructor().newInstance());
        }
        catch (ReflectiveOperationException e) {
            throw new QlException("Cannot create {}", type.getName(), e);
        }
    }

    /** Adds the result rows to the given table data ({@code new UcTablePageData()}, {@code formData.getUcTable()}) and returns it. */
    public D into(D target) {
        int maxRowCount = !hasLimit() && target instanceof AbstractTablePageData page ? page.getMaxRowCount() : 0;
        List<Field<?>> fields = selectList();
        Class<? extends AbstractTableRowData> rowType = target.getRowType();
        for (Selection s : selections) {
            PropertyAccess.requireWritable(rowType, (String) s.target());
        }
        QlExecutor.query(render(), "selectInto", maxRowCount > 0 ? maxRowCount + 1 : 0, 0, rs -> {
            int count = 0;
            while (rs.next()) {
                if (maxRowCount > 0 && count == maxRowCount) {
                    ((AbstractTablePageData) target).setLimitedResult(true);
                    break;
                }
                AbstractTableRowData row = target.addRow();
                for (int i = 0; i < fields.size(); i++) {
                    PropertyAccess.set(row, (String) selections.get(i).target(), Values.read(rs, i + 1, fields.get(i).type()));
                }
                count++;
            }
            return null;
        });
        return target;
    }
}
