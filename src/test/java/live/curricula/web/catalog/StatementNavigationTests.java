package live.curricula.web.catalog;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import live.curricula.web.catalog.StructuredKnowledge.*;
import org.junit.jupiter.api.Test;

class StatementNavigationTests {
    private static final String BASE = "https://example.org/";
    private static final String DIGEST = "e".repeat(64);

    private Entry entry(String id, String kind, String scope, String title, List<Condition> conditions) {
        var trace = new Trace("checked", BASE + "rule", "Rule",
                List.of(new Premise(BASE + "premise", "Recorded premise", null)));
        return new Entry(BASE + id, kind, title, "Text", "en", scope, "Scope", "published-reviewed",
                BASE + "source", null, conditions, trace);
    }

    private StatementNavigation nav(Entry... entries) {
        var article = new StructuredKnowledge("curricula-scientific-article/v1", BASE, DIGEST, List.of(entries));
        return StatementNavigation.from(article.sections(BASE, DIGEST));
    }

    @Test void scopeAndKindControlGroupingEvenWhenTitlesSuggestOtherRoles() {
        var n = nav(entry("a","observation","scoped","A theorem",null),
                entry("b","proposition","conditional","A property",null),
                entry("c","definition","equivalent","Definition",null),
                entry("d","definition","necessary","Characterization",null),
                entry("e","definition","descriptive","Another",null),
                entry("f","observation","conditional","Must be rejected",null));
        assertEquals(List.of("Descriptive definitions", "Equivalent characterizations", "Necessary conditions",
                "Conditional propositions", "Observations"), n.sections().stream().map(Section::title).toList());
        assertEquals(5, n.targets().size());
        assertNull(n.targets().get(BASE + "a").derivation());
        assertTrue(n.targets().get(BASE + "b").derivation().endsWith("-derivation"));
    }

    @Test void fragmentsSurviveRenamingReorderingAndSharedPremises() {
        var p = entry("p","proposition","conditional","First",null);
        var q = entry("q","proposition","conditional","First",null);
        var renamed = entry("p","proposition","conditional","Changed",null);
        var one = nav(p,q).targets().get(p.id());
        assertEquals(one, nav(q,renamed).targets().get(p.id()));
        assertTrue(one.id().matches("stmt-[0-9a-f]{24}"));
        assertNotEquals(one.premises(), nav(q).targets().get(q.id()).premises());
    }

    @Test void repeatedRolesGetDistinctLinksAndStayWithTheirParent() {
        var x = new Condition("invariant","One",null);
        var y = new Condition("invariant","Two",null);
        var a = entry("s","specification","algorithm-variant","Spec",List.of(x,y,x));
        var b = entry("s","specification","algorithm-variant","Spec",List.of(y,x,x));
        var ids = nav(a).targets().get(a.id()).conditions();
        assertEquals(3, ids.stream().distinct().count());
        assertEquals(ids.getFirst(), nav(b).targets().get(b.id()).conditions().get(1));
    }

    @Test void ambiguousOrMissingEntriesCannotProduceDanglingLinks() {
        var a = entry("obs","observation","scoped","Record",null);
        assertTrue(nav().targets().isEmpty());
        assertTrue(nav(a,a).targets().isEmpty());
        assertEquals(2, nav(a,a).sections().getFirst().items().size());
    }
}
