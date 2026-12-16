package dev.olli.application;

import static dev.olli.application.port.in.Column.CODE;
import static dev.olli.application.port.in.Column.SPEC;
import static dev.olli.application.port.in.Column.TEST;
import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.application.port.in.CheckStatus;
import dev.olli.application.port.in.CheckStatus.Group;
import dev.olli.application.port.in.Column;
import dev.olli.application.port.in.ColumnView;
import dev.olli.application.port.in.Health;
import dev.olli.application.port.in.Item;
import dev.olli.application.port.in.LineLink;
import dev.olli.application.port.in.Selection;
import dev.olli.application.port.in.TraceQuery;
import dev.olli.application.port.in.TraceView;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.mutation.MutationGate;
import dev.olli.domain.glossary.RawGlossary;
import dev.olli.domain.predicate.CompiledLine;
import dev.olli.domain.spec.BusinessLayer;
import dev.olli.domain.spec.CompiledBlock;
import dev.olli.domain.spec.RawScenario;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.CodeType.Kind;
import dev.olli.domain.trace.DeclaredTypes;
import dev.olli.domain.trace.TestCase;
import dev.olli.domain.trace.TestType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TraceBrowserTest {

    private static final RawGlossary GLOSSARY = new RawGlossary("glossary.yaml", Map.of(
            "context", "invoicing",
            "terms", Map.of(
                    "invoice.status", Map.of("type", "enum", "domain", "Invoice.status",
                            "values", List.of("ISSUED", "PAID", "DISPUTED"),
                            "synonyms", Map.of("PAID", List.of("settled", "cleared"), "DISPUTED", List.of("contested"))),
                    "invoice.fees", Map.of("type", "money", "domain", "Invoice.fees", "synonyms", List.of("surcharge"))),
            "events", Map.of("billing.run", Map.of("domain", "Billing", "synonyms", List.of("end-of-month run")),
                    "invoice.sent", Map.of("domain", "Send", "synonyms", List.of("mailing")))));

    private final List<RawScenario> scenarios = new ArrayList<>(List.of(
            scenario("INV-1", "approved", "Late fee", "invoice.status = ISSUED", "billing.run", "invoice.fees += 5"),
            scenario("INV-2", "approved", "Nothing more to pay", "invoice.status = PAID", "billing.run",
                    "invoice.fees unchanged"),
            scenario("INV-3", "draft", "Disputes wait", "invoice.status = DISPUTED", "billing.run",
                    "invoice.fees unchanged"),
            scenario("INV-4", "approved", "Send reminder", "invoice.status = ISSUED", "invoice.sent",
                    "invoice.fees unchanged")));
    private final List<TestType> tests = new ArrayList<>(List.of(
            test("a.LateFeeTest", "INV-1", "addsFivePercent"), test("a.PaidInvoicesTest", "INV-2", "addsNothing"),
            test("a.ReminderTest", "INV-4", "sendsMail"),
            new TestType("a.DatabaseTest", at("DatabaseTest"), Optional.empty(), Optional.of("mapping"), cases("stores")),
            new TestType("a.LostTest", at("LostTest"), Optional.empty(), Optional.empty(), cases("wanders"))));
    private final List<CodeType> code = new ArrayList<>(List.of(
            useCase("a.MonthlyBillingUseCase", List.of("run"), "INV-1", "INV-2"),
            useCase("a.ReminderUseCase", List.of("remind"), "INV-4"),
            useCase("a.IdleUseCase", List.of("idle"))));

    private static SourceLocation at(String file) {
        return new SourceLocation(file, 1);
    }

    private static List<TestCase> cases(String... names) {
        return List.of(names).stream().map(name -> new TestCase(name, 2, true)).toList();
    }

    private static TestType test(String name, String id, String... cases) {
        return new TestType(name, at(name), Optional.of(List.of(id)), Optional.empty(), cases(cases));
    }

    private static CodeType useCase(String name, List<String> methods, String... ids) {
        return new CodeType(name, at(name), Optional.of(List.of(ids)), true, Kind.CLASS, List.of(), methods);
    }

    private static RawScenario scenario(String id, String status, String title, String given, String when, String then) {
        return new RawScenario(at(id), title, List.of(List.of("@context:invoicing", "@owner:o", "@source:s",
                "@id:" + id, "@status:" + status)),
                new BusinessLayer(List.of("a situation"), List.of("something happens"), List.of("outcome of " + id)),
                List.of(new CompiledBlock(2, List.of(new CompiledLine(3, "Given " + given),
                        new CompiledLine(4, "When " + when), new CompiledLine(5, "Then " + then)))));
    }

    private TraceBrowser browser() {
        var check = new CheckProject(() -> new Outcome<>(List.of(GLOSSARY), List.of()),
                () -> new Outcome<>(List.copyOf(scenarios), List.of()),
                () -> new Outcome<>(new DeclaredTypes(List.copyOf(tests), List.copyOf(code)), List.of()),
                Optional::empty, Optional::empty, new MutationGate(80, List.of()));
        return new TraceBrowser(check, file -> List.of("source of " + file),
                (specId, step) -> specId.equals("INV-1") ? List.of(new LineLink(CODE, "a.X", 7)) : List.of());
    }

    private TraceView browse(Map<Column, String> searches, Selection... path) {
        return browser().browse(new TraceQuery(List.of(path), searches));
    }

    private TraceView select(Selection... path) {
        return browse(Map.of(), path);
    }

    private static Selection spec(String id) {
        return new Selection(SPEC, id);
    }

    private static Selection code(String id) {
        return new Selection(CODE, id);
    }

    private static Selection test(String id) {
        return new Selection(TEST, id);
    }

    private static List<String> ids(ColumnView<?> column) {
        return column.items().stream().map(Item::id).toList();
    }

    private List<String> searchSpecs(String text) {
        return ids(browse(Map.of(SPEC, text)).specs());
    }

    private static Item item(ColumnView<?> column, String id) {
        return column.items().stream().filter(item -> item.id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void listsEverythingByTitleWhenNothingIsSelected() {
        TraceView view = select();

        assertThat(view.specs().items()).extracting(Item::title)
                .containsExactly("Disputes wait", "Late fee", "Nothing more to pay", "Send reminder");
        assertThat(view.tests().items()).extracting(Item::title)
                .containsExactly("Database", "Late fee", "Lost", "Paid invoices", "Reminder");
        assertThat(view.code().items()).extracting(Item::title).containsExactly("Idle", "Monthly billing", "Reminder");
        assertThat(view.specs().shown()).isNull();
        assertThat(view.specs().detail()).isNull();
    }

    @Test
    void selectingASpecShowsItsTestsAndCode() {
        TraceView view = select(spec("INV-1"));

        assertThat(ids(view.specs())).as("the starting column stays complete").hasSize(4);
        assertThat(item(view.specs(), "INV-1").selected()).isTrue();
        assertThat(ids(view.tests())).containsExactly("a.LateFeeTest");
        assertThat(ids(view.code())).containsExactly("a.MonthlyBillingUseCase");
        assertThat(view.code().detail().source()).as("a single linked item opens by itself")
                .containsExactly("source of a.MonthlyBillingUseCase");
        assertThat(view.tests().detail().cases()).extracting("title").containsExactly("Adds five percent");
    }

    @Test
    void selectingAUseCaseShowsTheSpecsItServes() {
        TraceView view = select(code("a.MonthlyBillingUseCase"));

        assertThat(ids(view.specs())).containsExactly("INV-1", "INV-2");
        assertThat(ids(view.tests())).containsExactly("a.LateFeeTest", "a.PaidInvoicesTest");
        assertThat(ids(view.code())).hasSize(3);
        assertThat(view.specs().detail()).as("two candidates, so none opens").isNull();
        assertThat(item(view.code(), "a.MonthlyBillingUseCase").specIds()).containsExactly("INV-1", "INV-2");
    }

    @Test
    void laterSelectionsNarrowFurtherButNeverFilterEarlierColumns() {
        TraceView view = select(code("a.MonthlyBillingUseCase"), spec("INV-2"));

        assertThat(ids(view.specs())).containsExactly("INV-1", "INV-2");
        assertThat(ids(view.tests())).containsExactly("a.PaidInvoicesTest");
        assertThat(ids(view.code())).hasSize(3);
        assertThat(view.code().shown().id()).isEqualTo("a.MonthlyBillingUseCase");
    }

    @Test
    void selectingATestShowsItsSpecAndCode() {
        TraceView view = select(test("a.ReminderTest"));

        assertThat(ids(view.specs())).containsExactly("INV-4");
        assertThat(ids(view.code())).containsExactly("a.ReminderUseCase");
        assertThat(view.specs().detail().then()).extracting("text").containsExactly("outcome of INV-4");
    }

    @Test
    void anOrphanIsLinkedToNothing() {
        TraceView view = select(test("a.LostTest"));

        assertThat(view.specs().items()).isEmpty();
        assertThat(view.code().items()).isEmpty();
        assertThat(view.tests().problems()).containsExactly("orphan test: a.LostTest has no spec ID");
    }

    @Test
    void reportsSelectionsThatNoLongerExist() {
        TraceView view = select(spec("INV-9"), code("a.ReminderUseCase"));

        assertThat(view.missing()).containsExactly(spec("INV-9"));
        assertThat(ids(view.specs())).containsExactly("INV-4");
    }

    @Test
    void searchesSpecsByTextTitleIdAndSynonym() {
        assertThat(searchSpecs("LATE fee")).containsExactly("INV-1");
        assertThat(searchSpecs("outcome inv-2")).containsExactly("INV-2");
        assertThat(searchSpecs("settled")).as("synonym of PAID").containsExactly("INV-2");
        assertThat(searchSpecs("contested")).as("synonym of DISPUTED").containsExactly("INV-3");
        assertThat(searchSpecs("surcharge")).as("synonym of a term").hasSize(4);
        assertThat(searchSpecs("mailing")).as("synonym of an event").containsExactly("INV-4");
        assertThat(searchSpecs("  ")).hasSize(4);
        assertThat(searchSpecs("unicorn")).isEmpty();
    }

    @Test
    void searchesTestsByGroupAndCaseName() {
        assertThat(ids(browse(Map.of(TEST, "PaidInvoices")).tests())).containsExactly("a.PaidInvoicesTest");
        assertThat(ids(browse(Map.of(TEST, "five percent")).tests())).containsExactly("a.LateFeeTest");
        assertThat(ids(browse(Map.of(TEST, "sendsMail")).tests())).containsExactly("a.ReminderTest");
    }

    @Test
    void searchesCodeByClassAndMethodName() {
        assertThat(ids(browse(Map.of(CODE, "monthly billing")).code())).containsExactly("a.MonthlyBillingUseCase");
        assertThat(ids(browse(Map.of(CODE, "remind")).code())).containsExactly("a.ReminderUseCase");
        assertThat(ids(browse(Map.of(CODE, "idle")).code())).containsExactly("a.IdleUseCase");
    }

    @Test
    void searchAppliesWithinTheSelectionAndOnlyToItsColumn() {
        TraceView view = browse(Map.of(SPEC, "nothing"), code("a.MonthlyBillingUseCase"));

        assertThat(ids(view.specs())).containsExactly("INV-2");
        assertThat(ids(view.tests())).hasSize(2);
        assertThat(view.specs().search()).isEqualTo("nothing");
    }

    @Test
    void showsHealth() {
        scenarios.add(scenario("INV-5", "draft", "Clash", "invoice.status = PAID", "billing.run", "invoice.fees = 0"));
        tests.add(test("a.DisputeTest", "INV-3", "waits"));
        TraceView view = select();

        assertThat(item(view.specs(), "INV-1").health()).isEqualTo(Health.OK);
        assertThat(item(view.specs(), "INV-3").health()).isEqualTo(Health.INACTIVE);
        assertThat(item(view.specs(), "INV-2").health()).as("contradicted by INV-5").isEqualTo(Health.PROBLEM);
        assertThat(item(view.specs(), "INV-5").health()).as("a draft can have a problem too").isEqualTo(Health.PROBLEM);
        assertThat(item(view.tests(), "a.LateFeeTest").health()).isEqualTo(Health.OK);
        assertThat(item(view.tests(), "a.DatabaseTest").health()).isEqualTo(Health.OK);
        assertThat(item(view.tests(), "a.DisputeTest").health()).isEqualTo(Health.INACTIVE);
        assertThat(item(view.tests(), "a.LostTest").health()).isEqualTo(Health.PROBLEM);
        assertThat(item(view.code(), "a.IdleUseCase").health()).isEqualTo(Health.PROBLEM);
    }

    @Test
    void groupsCheckResultsAndLinksThemToItems() {
        scenarios.add(scenario("INV-5", "approved", "Clash", "invoice.status = PAID", "billing.run", "invoice.fees = 0"));
        CheckStatus status = browser().status();

        assertThat(status.passed()).isFalse();
        assertThat(status.groups()).extracting(Group::kind)
                .containsExactly(Group.Kind.CONTRADICTIONS, Group.Kind.ORPHANS, Group.Kind.OTHER);
        assertThat(status.groups().getFirst().problems()).singleElement().satisfies(problem ->
                assertThat(problem.about()).containsExactly(spec("INV-5"), spec("INV-2")));
        assertThat(status.groups().get(1).problems()).extracting("message")
                .contains("orphan test: a.LostTest has no spec ID", "orphan spec: INV-5 has no test group");
        assertThat(status.errors()).isEqualTo(5);
        assertThat(status.groups().stream().mapToInt(group -> group.problems().size()).sum())
                .isEqualTo((int) (status.errors() + status.warnings() + status.hints()));
    }

    @Test
    void stepsCarryTheLinksTheyAreGiven() {
        assertThat(select(spec("INV-1")).specs().detail().then().getFirst().links())
                .containsExactly(new LineLink(CODE, "a.X", 7));
    }

    @Test
    void seesChangesOnlyAfterARefresh() {
        TraceBrowser browser = browser();
        var all = new TraceQuery(List.of(), Map.of());
        scenarios.removeLast();
        // The sources above copy the list on each load.
        assertThat(browser.browse(all).specs().items()).hasSize(4);
        browser.refresh();
        assertThat(browser.browse(all).specs().items()).hasSize(3);
    }
}
