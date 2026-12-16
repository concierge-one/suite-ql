package ch.lxrin.ql.testdb;

import ch.lxrin.ql.QL;
import ch.lxrin.ql.entity.QlEntityListener;
import ch.lxrin.ql.query.Update;

import java.util.ArrayList;
import java.util.List;

public class UcListener implements QlEntityListener<Uc> {

    public static final Long ACTIVE_CODE = 10L;
    public static final List<String> EVENTS = new ArrayList<>();

    @Override
    public void beforeInsert(Uc uc) {
        EVENTS.add("beforeInsert " + uc.name());
        if (uc.statusUid() == null) {
            uc.setStatusUid(ACTIVE_CODE);
        }
        if (uc.active() == null) {
            uc.setActive(true);
        }
    }

    @Override
    public void afterInsert(Uc uc) {
        EVENTS.add("afterInsert " + uc.ucNr());
    }

    @Override
    public void beforeUpdate(Uc uc) {
        EVENTS.add("beforeUpdate " + uc.ucNr());
        uc.setChangedAt(new java.util.Date());
    }

    @Override
    public void beforeDelete(Uc uc) {
        EVENTS.add("beforeDelete " + uc.ucNr());
    }

    @Override
    public void beforeUpdateStatement(Update<Uc> update) {
        Uc_ uc = (Uc_) update.table();
        if (!update.isSet(uc.changedAt)) {
            update.set(uc.changedAt, QL.now());
        }
        EVENTS.add("beforeUpdateStatement");
    }

    @Override
    public void afterUpdateStatement(Update<Uc> update, int rows) {
        EVENTS.add("afterUpdateStatement " + rows);
    }
}
