package ch.lxrin.ql.entity;

import ch.lxrin.ql.runtime.QlException;

/**
 * A save found the row changed or deleted since it was loaded: its {@code @Version} no longer matches. LxrinQL
 * does not roll back; the Scout transaction does, as for any exception.
 */
public class QlOptimisticLockException extends QlException {

    private static final long serialVersionUID = 1L;

    private final String table;
    private final transient Object key;

    /** Creates the exception for the row of the table with the key. */
    public QlOptimisticLockException(String table, Object key, Object version) {
        super("{} with key {} was changed or deleted by someone else (loaded version {})", table, key, version);
        this.table = table;
        this.key = key;
    }

    /** The table. */
    public String getTable() {
        return table;
    }

    /** The key of the row. */
    public Object getKey() {
        return key;
    }
}
