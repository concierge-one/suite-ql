package ch.lxrin.ql;

import ch.lxrin.ql.entity.QlOptimisticLockException;
import ch.lxrin.ql.entity.QlValidationException;
import ch.lxrin.ql.runtime.QlException;
import ch.lxrin.ql.testdb.RecordingDebugListener;
import ch.lxrin.ql.testdb.Role;
import ch.lxrin.ql.testdb.Role_;
import ch.lxrin.ql.testdb.Uc;
import ch.lxrin.ql.testdb.UcBean;
import ch.lxrin.ql.testdb.UcListener;
import ch.lxrin.ql.testdb.UcRepository;
import ch.lxrin.ql.testdb.UcRole;
import ch.lxrin.ql.testdb.UcRole_;
import ch.lxrin.ql.testdb.UcTablePageData;
import ch.lxrin.ql.testdb.UcTablePageData.UcTableRowData;
import ch.lxrin.ql.testdb.UcText;
import ch.lxrin.ql.testdb.UcText_;
import ch.lxrin.ql.testdb.Uc_;

import org.eclipse.scout.rt.platform.BEANS;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static ch.lxrin.ql.QL.and;
import static ch.lxrin.ql.QL.asc;
import static ch.lxrin.ql.QL.count;
import static ch.lxrin.ql.QL.eq;
import static ch.lxrin.ql.QL.in;
import static ch.lxrin.ql.QL.isTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoutIntegrationTest {

    record UcTriple(Long nr, String name, String text) {
    }

    private UcRepository repo;

    @BeforeAll
    static void startScout() {
        ScoutPostgres.start();
    }

    @BeforeEach
    void data() {
        ScoutPostgres.truncate();
        repo = BEANS.get(UcRepository.class);
        ScoutPostgres.inTransaction(() -> {
            UcText de = BEANS.get(UcTextRepository.class).createEntity();
            de.setText("Hallo");
            de.setLang("de");
            BEANS.get(UcTextRepository.class).save(de);

            List<Uc> ucs = new ArrayList<>();
            for (String name : List.of("Alpha", "Beta", "Gamma")) {
                Uc uc = repo.createEntity();
                uc.setName(name);
                uc.setTextNr(name.equals("Gamma") ? null : de.textNr());
                ucs.add(uc);
            }
            repo.saveAll(ucs);

            Role admin = BEANS.get(RoleRepository.class).createEntity();
            admin.setKey(100L);
            admin.setUser("admin");
            BEANS.get(RoleRepository.class).save(admin);
            UcRole link = BEANS.get(UcRoleRepository.class).createEntity();
            link.setUcNr(1L);
            link.setRoleNr(100L);
            BEANS.get(UcRoleRepository.class).save(link);
        });
        UcListener.EVENTS.clear();
        RecordingDebugListener.EVENTS.clear();
    }

    @Test
    void selectIntoScoutTablePageData() {
        UcTablePageData pageData = ScoutPostgres.inTransaction(() -> {
            Uc_ uc = new Uc_("u");
            UcText_ ucText = new UcText_("t");
            return QL.selectInto(UcTablePageData.class, uc, (c, b) -> c
                    .select(uc.ucNr, UcTableRowData.ucNr)
                    .select(uc.name, UcTableRowData.name)
                    .select(ucText.text, UcTableRowData.text)
                    .select(uc.createdAt, UcTableRowData.createdAt)
                    .leftOuterJoinImplicit(uc.joinUcText(), ucText.getAlias())
                    .where(isTrue(uc.active))
                    .orderBy(asc(uc.ucNr)))
                    .into(new UcTablePageData());
        });
        assertEquals(3, pageData.getRowCount());
        assertEquals("Alpha", pageData.rowAt(0).getName());
        assertEquals("Hallo", pageData.rowAt(0).getText());
        assertNull(pageData.rowAt(2).getText());
        assertNotNull(pageData.rowAt(0).getCreatedAt());
        assertFalse(pageData.isLimitedResult());
    }

    @Test
    void selectIntoHonoursMaxRowCountAndConvertsTypes() {
        UcTablePageData pageData = new UcTablePageData();
        pageData.setMaxRowCount(2);
        ScoutPostgres.inTransaction(() -> {
            Uc_ uc = new Uc_("u");
            UcRole_ r = new UcRole_("r");
            QL.selectInto(UcTablePageData.class, uc, (c, b) -> c
                    .select(uc.ucNr, UcTableRowData.ucNr)
                    .select(count(r.ucRoleNr), UcTableRowData.roleCount) // Long into an Integer property
                    .leftOuterJoinImplicit(uc.joinUcRoles(), r)
                    .groupBy(uc.ucNr)
                    .orderBy(asc(uc.ucNr)))
                    .into(pageData);
        });
        assertEquals(2, pageData.getRowCount());
        assertTrue(pageData.isLimitedResult());
        assertEquals(1, pageData.rowAt(0).getRoleCount());
    }

    @Test
    void contributionResults() {
        ScoutPostgres.inTransaction(() -> {
            Uc_ uc = new Uc_("u");
            UcText_ ucText = new UcText_("t");

            String name = QL.createContribution(String.class, uc, (c, b) -> c
                    .select(uc.name)
                    .where(eq(uc.ucNr, b.setLong(2L))))
                    .uniqueResult();
            assertEquals("Beta", name);

            List<Long> nrs = QL.createContribution(Long.class, uc, (c, b) -> c.select(uc.ucNr).orderBy(asc(uc.ucNr))).list();
            assertEquals(List.of(1L, 2L, 3L), nrs);

            List<UcTriple> triples = QL.createContribution(Object.class, uc, (c, b) -> c
                    .select(uc.ucNr, uc.name, ucText.text)
                    .joinImplicit(uc.joinUcText(), ucText.getAlias())
                    .orderBy(asc(uc.ucNr)))
                    .list(row -> new UcTriple(row.get(uc.ucNr), row.get(uc.name), row.get(ucText.text)));
            assertEquals(List.of(new UcTriple(1L, "Alpha", "Hallo"), new UcTriple(2L, "Beta", "Hallo")), triples);

            List<UcTriple> records = QL.createContribution(UcTriple.class, uc, (c, b) -> c
                    .select(uc.ucNr, uc.name, ucText.text)
                    .join(eq(uc.textNr, ucText.textNr))
                    .orderBy(asc(uc.ucNr)))
                    .list();
            assertEquals(triples, records);

            List<UcBean> beans = QL.createContribution(UcBean.class, uc, (c, b) -> c
                    .select(uc.ucNr, UcBean::setNr)
                    .select(uc.name, "name")
                    .where(in(uc.ucNr, b.setLongList(List.of(1L, 3L))))
                    .orderBy(asc(uc.ucNr)))
                    .list();
            assertEquals("Gamma", beans.get(1).getName());
            assertEquals(3L, beans.get(1).getNr());

            List<Uc> entities = QL.createContribution(Uc.class, uc, (c, b) -> c.where(isTrue(uc.active)).orderBy(asc(uc.ucNr))).list();
            assertEquals(3, entities.size());
            assertEquals("Hallo", entities.getFirst().joinUcText().text());

            assertEquals(3, QL.createContribution(Long.class, uc, (c, b) -> c.select(uc.ucNr)).count());
            assertTrue(QL.createContribution(Long.class, uc, (c, b) -> c.select(uc.ucNr).where(eq(uc.name, "Beta"))).exists());
            assertNull(QL.createContribution(String.class, uc, (c, b) -> c.select(uc.name).where(eq(uc.ucNr, 99L))).uniqueResult());
            assertThrows(QlException.class, () -> QL.createContribution(String.class, uc, (c, b) -> c.select(uc.name)).uniqueResult());

            List<String> streamed = new ArrayList<>();
            QL.createContribution(String.class, uc, (c, b) -> c.select(uc.name).orderBy(asc(uc.name))).forEach(streamed::add);
            assertEquals(List.of("Alpha", "Beta", "Gamma"), streamed);
        });
    }

    @Test
    void repositoryAndListener() {
        ScoutPostgres.inTransaction(() -> {
            Uc uc = repo.createEntity();
            uc.setKey(repo.createKey());
            uc.setName("Delta");
            repo.save(uc);
            assertEquals(4L, uc.ucNr());
            assertEquals(UcListener.ACTIVE_CODE, uc.statusUid()); // set by the listener before the INSERT
            assertNotNull(uc.createdAt());                         // database default, read back with RETURNING
            assertEquals(List.of("beforeInsert Delta", "afterInsert 4"), UcListener.EVENTS);

            Uc loaded = repo.findByKey(4L);
            assertEquals(uc, loaded);
            loaded.setName("Delta 2");
            repo.save(loaded);
            assertNotNull(repo.findByKey(4L).changedAt());
            assertEquals("Delta 2", repo.findByKey(4L).name());

            Uc alpha = repo.findByKey(1L);
            assertEquals(1, alpha.joinUcRoles().size());
            assertEquals("admin", alpha.joinRoles().getFirst().user());
            assertEquals("admin", alpha.joinUcRoles().getFirst().joinRole().user());

            assertTrue(repo.deleteByKey(4L));
            assertFalse(repo.existsByKey(4L));
            assertEquals(3, repo.findAll().size());
            assertEquals(2, repo.findByKeys(List.of(1L, 2L, 77L)).size());
        });
    }

    @Test
    void optimisticLockingBetweenTwoSessions() {
        Uc first = ScoutPostgres.inTransaction(() -> repo.findByKey(1L));
        Uc second = ScoutPostgres.inTransaction(() -> repo.findByKey(1L));
        assertEquals(0L, first.version());

        first.setName("Alpha (first)");
        ScoutPostgres.inTransaction(() -> repo.save(first));
        assertEquals(1L, first.version()); // the entity carries the new version

        second.setName("Alpha (second)");
        QlOptimisticLockException e = assertThrows(QlOptimisticLockException.class,
                () -> ScoutPostgres.inTransaction(() -> repo.save(second)));
        assertEquals("uc", e.getTable());
        assertEquals(1L, e.getKey());

        Uc stored = ScoutPostgres.inTransaction(() -> repo.findByKey(1L));
        assertEquals("Alpha (first)", stored.name());
        assertEquals(1L, stored.version());

        // saving again works and counts on
        first.setName("Alpha (again)");
        ScoutPostgres.inTransaction(() -> repo.save(first));
        assertEquals(2L, first.version());
    }

    @Test
    void optimisticLockingInSaveAll() {
        List<Uc> stale = ScoutPostgres.inTransaction(() -> repo.findByKeys(List.of(1L, 2L)));
        ScoutPostgres.inTransaction(() -> {
            Uc beta = repo.findByKey(2L);
            beta.setName("Beta (other session)");
            repo.save(beta);
        });
        for (Uc uc : stale) {
            uc.setName(uc.name() + " (stale)");
        }
        QlOptimisticLockException e = assertThrows(QlOptimisticLockException.class,
                () -> ScoutPostgres.inTransaction(() -> repo.saveAll(stale)));
        assertEquals(2L, e.getKey());
        // the whole Scout transaction was rolled back, also the update of row 1
        assertEquals("Alpha", ScoutPostgres.inTransaction(() -> repo.findByKey(1L).name()));

        List<Uc> fresh = ScoutPostgres.inTransaction(() -> repo.findByKeys(List.of(1L, 2L)));
        fresh.forEach(uc -> uc.setActive(false));
        ScoutPostgres.inTransaction(() -> repo.saveAll(fresh));
        assertEquals(List.of(1L, 2L), fresh.stream().map(Uc::version).toList());
    }

    @Test
    void insertStartsAtVersionZeroAndCreateUpdateIncrements() {
        ScoutPostgres.inTransaction(() -> {
            Uc uc = repo.createEntity();
            uc.setName("Epsilon");
            repo.save(uc);
            assertEquals(0L, uc.version());

            Uc_ u = new Uc_("u");
            QL.createUpdate(u, (c, b) -> c.set(u.active, false).where(eq(u.ucNr, uc.ucNr()))).execute();
            QL.createUpdate(u, (c, b) -> c.set(u.active, true).where(eq(u.ucNr, uc.ucNr()))).execute();
            assertEquals(2L, repo.findByKey(uc.ucNr()).version());
        });
    }

    @Test
    void tableWithoutVersionIsUnchanged() {
        ScoutPostgres.inTransaction(() -> {
            var texts = BEANS.get(UcTextRepository.class);
            UcText a = texts.findByKey(1L);
            UcText b = texts.findByKey(1L);
            a.setText("A");
            texts.save(a);
            b.setText("B");
            texts.save(b); // last write wins without @Version
            assertEquals("B", texts.findByKey(1L).text());
        });
    }

    @Test
    void validationBeforeSql() {
        ScoutPostgres.inTransaction(() -> {
            Uc uc = repo.createEntity();
            uc.setName(null);
            assertThrows(QlValidationException.class, () -> repo.save(uc));
            uc.setName("x".repeat(201));
            assertThrows(QlValidationException.class, () -> repo.save(uc));
        });
    }

    @Test
    void updateAndDeleteStatementsRunTheListener() {
        int updated = ScoutPostgres.inTransaction(() -> {
            Uc_ uc = new Uc_("u");
            return QL.createUpdate(uc, (c, b) -> c
                    .set(uc.active, b.setBoolean(false))
                    .where(and(eq(uc.name, b.setString("Gamma")))))
                    .execute();
        });
        assertEquals(1, updated);
        assertEquals(List.of("beforeUpdateStatement", "afterUpdateStatement 1"), UcListener.EVENTS);
        ScoutPostgres.inTransaction(() -> {
            Uc gamma = repo.findByKey(3L);
            assertFalse(gamma.active());
            assertNotNull(gamma.changedAt()); // set by beforeUpdateStatement

            Uc_ uc = new Uc_("u");
            assertEquals(1, QL.createDelete(uc, (c, b) -> c.where(eq(uc.active, b.setBoolean(false)))).execute());
        });
    }

    @Test
    void rollbackWithScoutTransaction() {
        assertThrows(IllegalStateException.class, () -> ScoutPostgres.inTransaction(() -> {
            Uc uc = repo.findByKey(1L);
            uc.setName("Changed");
            repo.save(uc);
            throw new IllegalStateException("abort");
        }));
        assertEquals("Alpha", ScoutPostgres.inTransaction(() -> repo.findByKey(1L).name()));
        assertTrue(RecordingDebugListener.EVENTS.stream().anyMatch(e -> e.startsWith("rolled back")));
    }

    @Test
    void debugListenerSeesSessionsAndInlinedSql() {
        ScoutPostgres.inTransaction(() -> repo.findByKey(2L));
        List<String> events = RecordingDebugListener.EVENTS;
        assertTrue(events.getFirst().startsWith("opened #"), events.toString());
        assertTrue(events.get(1).endsWith("FROM uc e WHERE e.uc_nr = 2"), events.toString());
        assertTrue(events.getLast().startsWith("committed #"), events.toString());
    }

    @Test
    void uniqueViolationIsReported() {
        QlException e = assertThrows(QlException.class, () -> ScoutPostgres.inTransaction(() -> {
            Uc uc = repo.createEntity();
            uc.setName("Alpha");
            repo.save(uc);
        }));
        assertTrue(e.isUniqueViolation(), e.getMessage());
    }

    @Test
    void noTransactionNoStatement() {
        Uc_ uc = new Uc_("u");
        assertThrows(QlException.class, () -> QL.createContribution(Long.class, uc, (c, b) -> c.select(uc.ucNr)).list());
    }

    @Test
    void reservedWordColumn() {
        String user = ScoutPostgres.inTransaction(() -> {
            Role_ role = new Role_("r");
            return QL.createContribution(String.class, role, (c, b) -> c.select(role.user).where(eq(role.roleNr, 100L))).uniqueResult();
        });
        assertEquals("admin", user);
    }

    public static class UcTextRepository extends ch.lxrin.ql.repository.AbstractQlRepository<UcText, Long> {
    }

    public static class RoleRepository extends ch.lxrin.ql.repository.AbstractQlRepository<Role, Long> {
    }

    public static class UcRoleRepository extends ch.lxrin.ql.repository.AbstractQlRepository<UcRole, Long> {
    }
}
