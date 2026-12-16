package ch.lxrin.ql;

import ch.lxrin.ql.query.Binds;
import ch.lxrin.ql.query.Condition;
import ch.lxrin.ql.query.RenderedSql;
import ch.lxrin.ql.testdb.Role;
import ch.lxrin.ql.testdb.Role_;
import ch.lxrin.ql.testdb.Uc;
import ch.lxrin.ql.testdb.UcRole_;
import ch.lxrin.ql.testdb.UcText_;
import ch.lxrin.ql.testdb.Uc_;

import org.junit.jupiter.api.Test;

import java.util.List;

import static ch.lxrin.ql.QL.and;
import static ch.lxrin.ql.QL.asc;
import static ch.lxrin.ql.QL.containsIgnoreCase;
import static ch.lxrin.ql.QL.count;
import static ch.lxrin.ql.QL.desc;
import static ch.lxrin.ql.QL.eq;
import static ch.lxrin.ql.QL.exists;
import static ch.lxrin.ql.QL.in;
import static ch.lxrin.ql.QL.isTrue;
import static ch.lxrin.ql.QL.ne;
import static ch.lxrin.ql.QL.or;
import static ch.lxrin.ql.QL.when;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenderTest {

    private final Uc_ uc = new Uc_("u");
    private final UcText_ ucText = new UcText_("t");

    @Test
    void contributionWithWhereAndBinds() {
        var c = QL.createContribution(String.class, uc, (s, b) -> s
                .select(uc.name)
                .where(and(eq(uc.ucNr, b.setLong(5L)), isTrue(uc.active))));
        RenderedSql sql = c.render();
        assertEquals("SELECT u.name FROM uc u WHERE u.uc_nr = ? AND u.active IS TRUE", sql.sql());
        assertEquals(List.of(5L), sql.values());
    }

    @Test
    void implicitJoins() {
        UcRole_ r = new UcRole_("r");
        Role_ role = new Role_("ro");
        var c = QL.createContribution(Object.class, uc, (s, b) -> s
                .select(uc.name, ucText.text, r.roleNr, role.user)
                .joinImplicit(uc.joinUcText(), ucText.getAlias())
                .leftOuterJoinImplicit(uc.joinUcRoles(), r)
                .leftOuterJoinImplicit(uc.joinRoles(), role.getAlias()));
        assertEquals("SELECT u.name, t.text, r.role_nr, ro.\"user\" FROM uc u"
                + " JOIN uc_text t ON t.text_nr = u.text_nr"
                + " LEFT OUTER JOIN uc_role r ON r.uc_nr = u.uc_nr"
                + " LEFT OUTER JOIN uc_role ro_link ON ro_link.uc_nr = u.uc_nr"
                + " LEFT OUTER JOIN role ro ON ro.role_nr = ro_link.role_nr", c.toString());
    }

    @Test
    void joinWithInferredTable() {
        var c = QL.createContribution(Object.class, uc, (s, b) -> s
                .select(uc.name, ucText.text)
                .join(eq(uc.textNr, ucText.textNr))
                .leftOuterJoin(new UcRole_("r"), Condition.NONE.and(eq(uc.ucNr, uc.ucNr))));
        assertEquals("SELECT u.name, t.text FROM uc u JOIN uc_text t ON u.text_nr = t.text_nr"
                + " LEFT OUTER JOIN uc_role r ON u.uc_nr = u.uc_nr", c.toString());
    }

    @Test
    void joinNeedsExactlyOneNewTable() {
        assertThrows(IllegalArgumentException.class, () -> QL.createContribution(Object.class, uc, (s, b) -> s
                .select(uc.name).join(eq(uc.ucNr, uc.ucNr))));
        assertThrows(IllegalArgumentException.class, () -> QL.createContribution(Object.class, uc, (s, b) -> s
                .select(uc.name).joinImplicit(uc.joinUcText(), "u")));
    }

    @Test
    void nullBindsBecomeIsNullAndOptionalConditionsDisappear() {
        String search = null;
        var c = QL.createContribution(Long.class, uc, (s, b) -> s
                .select(uc.ucNr)
                .where(and(eq(uc.textNr, b.setLong(null)), ne(uc.statusUid, b.setLong(null)),
                        when(search != null, () -> containsIgnoreCase(uc.name, search)))));
        assertEquals("SELECT u.uc_nr FROM uc u WHERE u.text_nr IS NULL AND u.status_uid IS NOT NULL", c.toString());
    }

    @Test
    void listsAreOneArrayBind() {
        var c = QL.createContribution(Long.class, uc, (s, b) -> s
                .select(uc.ucNr)
                .where(or(in(uc.ucNr, b.setLongList(List.of(1L, 2L, 3L))), containsIgnoreCase(uc.name, "50%_")))
                .orderBy(desc(uc.ucNr)));
        RenderedSql sql = c.render();
        assertEquals("SELECT u.uc_nr FROM uc u WHERE u.uc_nr = ANY(?) OR u.name ILIKE ? ORDER BY u.uc_nr DESC", sql.sql());
        assertEquals("%50\\%\\_%", sql.values().get(1));
    }

    @Test
    void groupByHavingAndSubselect() {
        UcRole_ r = new UcRole_("r");
        var c = QL.createContribution(Object.class, uc, (s, b) -> s
                .select(uc.name, count())
                .where(exists(QL.subselect(r, (sub, b2) -> sub.select(r.ucRoleNr).where(eq(r.ucNr, uc.ucNr)))))
                .groupBy(uc.name)
                .having(QL.gt(count(), 1L))
                .orderBy(asc(uc.name))
                .limit(10).offset(20));
        assertEquals("SELECT u.name, count(*) FROM uc u WHERE EXISTS (SELECT r.uc_role_nr FROM uc_role r WHERE r.uc_nr = u.uc_nr)"
                + " GROUP BY u.name HAVING count(*) > ? ORDER BY u.name ASC LIMIT 10 OFFSET 20", c.toString());
    }

    @Test
    void updateAndDelete() {
        Binds binds = new Binds();
        binds.setLong("nr", 7L);
        var update = QL.createUpdate(uc, binds, (c, b) -> c
                .set(uc.name, b.setString("Neu"))
                .setNull(uc.textNr)
                .where(eq(uc.ucNr, b.get("nr"))));
        RenderedSql sql = update.render();
        assertEquals("UPDATE uc u SET name = ?, text_nr = ?, version = u.version + 1 WHERE u.uc_nr = ?", sql.sql());
        assertEquals(java.util.Arrays.asList("Neu", null, 7L), sql.values());

        var delete = QL.createDelete(uc, (c, b) -> c.where(eq(uc.active, false)));
        assertEquals("DELETE FROM uc u WHERE u.active = ?", delete.toString());
    }

    @Test
    void versionIsIncrementedUnlessSetAndOnlyWhereDeclared() {
        var explicit = QL.createUpdate(uc, (c, b) -> c.set(uc.version, 5L).where(eq(uc.ucNr, 1L)));
        assertEquals("UPDATE uc u SET version = ? WHERE u.uc_nr = ?", explicit.toString());

        var noVersion = QL.createUpdate(ucText, (c, b) -> c.set(ucText.text, "x").where(eq(ucText.textNr, 1L)));
        assertEquals("UPDATE uc_text t SET text = ? WHERE t.text_nr = ?", noVersion.toString());
        assertEquals("version", Uc_.MODEL.version().orElseThrow().nativeName());
        assertTrue(UcText_.MODEL.version().isEmpty());
    }

    @Test
    void writesWithoutWhereAreRefused() {
        var update = QL.createUpdate(uc, (c, b) -> c.set(uc.name, "x"));
        assertThrows(IllegalStateException.class, update::render);
        assertEquals("UPDATE uc u SET name = ?, version = u.version + 1", update.all().toString());
        assertThrows(IllegalStateException.class, () -> QL.createDelete(uc, (c, b) -> {
        }).render());
    }

    @Test
    void reservedWordsAreQuoted() {
        Role_ role = new Role_();
        var c = QL.createContribution(Role.class, role, (s, b) -> s.where(eq(role.user, "admin")));
        assertEquals("SELECT role.role_nr, role.\"user\" FROM role role WHERE role.\"user\" = ?", c.toString());
    }

    @Test
    void entityModel() {
        var model = Uc_.MODEL;
        assertEquals(Uc.class, model.type());
        assertEquals("uc_uc_nr_seq", model.sequence());
        assertEquals("uc_nr", model.requireId().nativeName());
        assertEquals(3, model.relations().size());
        assertTrue(model.column("name").orElseThrow().notNull());
        assertEquals(200, model.column("name").orElseThrow().length());
        assertTrue(model.column("name").orElseThrow().unique());
        assertFalse(model.column("text_nr").orElseThrow().unique());
        assertFalse(model.requireId().unique());
    }
}
