package ch.lxrin.ql.it.restart;

import ch.lxrin.ql.it.db.NoteRepositoryBase;
import ch.lxrin.ql.runtime.QueryContext;

/** A repository of the application, listed in its own {@code META-INF/lxrin-ql/repositories}. */
public class RestartNoteRepository extends NoteRepositoryBase {

    public RestartNoteRepository(QueryContext context) {
        super(context);
    }
}
