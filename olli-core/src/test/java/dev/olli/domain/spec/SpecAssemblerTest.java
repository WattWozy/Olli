package dev.olli.domain.spec;

import static org.assertj.core.api.Assertions.assertThat;

import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.finding.SourceLocation;
import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.glossary.Term;
import dev.olli.domain.glossary.TermType;
import dev.olli.domain.glossary.Event;
import dev.olli.domain.predicate.CompiledLine;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SpecAssemblerTest {

    private static final Map<String, Glossary> GLOSSARIES = Map.of("invoicing", new Glossary("invoicing",
            Map.of("a", new Term("a", TermType.INTEGER, List.of(), List.of(), Map.of(), "A.a")),
            Map.of("e", new Event("e", List.of(), "E")), Map.of()));
    private static final BusinessLayer BUSINESS = new BusinessLayer(List.of("g"), List.of("w"), List.of("t"));
    private static final List<String> TAGS = List.of("@id:INV-1", "@status:approved", "@owner:niklas", "@source:chat");

    private static RawScenario raw(List<String> tags, BusinessLayer business, List<CompiledBlock> blocks) {
        return new RawScenario(new SourceLocation("s.feature", 5), "Title",
                List.of(List.of("@context:invoicing"), tags), business, blocks);
    }

    private static CompiledBlock block(String given) {
        return new CompiledBlock(8, List.of(new CompiledLine(9, "Given " + given), new CompiledLine(10, "When e"),
                new CompiledLine(11, "Then a unchanged")));
    }

    private static Outcome<SpecSet> assemble(RawScenario... scenarios) {
        return SpecAssembler.assemble(List.of(scenarios), GLOSSARIES);
    }

    private static Outcome<SpecSet> withTags(String... tags) {
        return assemble(raw(List.of(tags), BUSINESS, List.of(block("a = 1"))));
    }

    private static List<String> messages(Outcome<?> outcome) {
        return outcome.findings().stream().map(Finding::message).toList();
    }

    @Test
    void buildsSpecWithBothLayers() {
        var outcome = assemble(raw(TAGS, BUSINESS, List.of(block("a = 1"))));

        assertThat(outcome.findings()).isEmpty();
        assertThat(outcome.value().specs()).singleElement().satisfies(spec -> {
            assertThat(spec.id()).isEqualTo("INV-1");
            assertThat(spec.status()).isEqualTo(SpecStatus.APPROVED);
            assertThat(spec.context()).isEqualTo("invoicing");
            assertThat(spec.owner()).isEqualTo("niklas");
            assertThat(spec.source()).isEqualTo("chat");
            assertThat(spec.business()).isEqualTo(BUSINESS);
            assertThat(spec.compiled()).isPresent();
        });
    }

    @Test
    void reportsMissingAndMalformedId() {
        assertThat(messages(withTags("@status:draft", "@owner:n", "@source:s"))).containsExactly("scenario has no @id");
        assertThat(messages(withTags("@id:first one", "@status:draft", "@owner:n", "@source:s")))
                .containsExactly("invalid spec ID 'first one', expected e.g. INV-012");
    }

    @Test
    void reportsDuplicateId() {
        var scenario = raw(TAGS, BUSINESS, List.of(block("a = 1")));
        var outcome = assemble(scenario, scenario);

        assertThat(messages(outcome)).containsExactly("duplicate spec ID INV-1, first used at s.feature:5");
        assertThat(outcome.value().specs()).hasSize(1);
    }

    @Test
    void reportsMissingMetadataButRemembersTheId() {
        var outcome = withTags("@id:INV-1", "@owner:");

        assertThat(messages(outcome)).containsExactly("INV-1: missing @owner", "INV-1: missing @source", "INV-1: missing @status");
        assertThat(outcome.value().specs()).isEmpty();
        assertThat(outcome.value().knownIds()).containsExactly("INV-1");
    }

    @Test
    void reportsInvalidStatusAndRepeatedTag() {
        assertThat(messages(withTags("@id:INV-1", "@owner:a", "@owner:b", "@source:s", "@status:done")))
                .containsExactly("INV-1: more than one @owner", "INV-1: invalid status 'done'");
    }

    @Test
    void scenarioTagOverridesFeatureTag() {
        var outcome = withTags("@id:INV-1", "@status:draft", "@owner:n", "@source:s", "@context:sales");

        assertThat(messages(outcome)).containsExactly("INV-1: no glossary for context 'sales'");
    }

    @Test
    void reportsIncompleteBusinessLayer() {
        var business = new BusinessLayer(List.of(), List.of("w"), List.of());

        assertThat(messages(assemble(raw(TAGS, business, List.of(block("a = 1"))))))
                .containsExactly("INV-1: business layer has no Given", "INV-1: business layer has no Then");
    }

    @Test
    void reportsMissingOrRepeatedCompiledLayer() {
        assertThat(messages(assemble(raw(TAGS, BUSINESS, List.of())))).containsExactly("INV-1: compiled layer missing");
        assertThat(messages(assemble(raw(TAGS, BUSINESS, List.of(block("a = 1"), block("a = 1"))))))
                .containsExactly("INV-1: more than one compiled layer");
    }

    @Test
    void reportsSyntaxErrorAtItsLine() {
        var outcome = assemble(raw(TAGS, BUSINESS, List.of(block("a ="))));

        assertThat(outcome.findings()).singleElement().satisfies(finding -> {
            assertThat(finding.requirement()).isEqualTo("SPEC-03");
            assertThat(finding.location().line()).isEqualTo(9);
        });
        assertThat(outcome.value().specs()).singleElement()
                .satisfies(spec -> assertThat(spec.compiled()).isEmpty());
    }

    @Test
    void reportsUndefinedTerm() {
        assertThat(messages(assemble(raw(TAGS, BUSINESS, List.of(block("client.vip = true"))))))
                .containsExactly("INV-1: undefined term: client.vip");
    }

    @Test
    void reportsTypeProblemsOnceTheVocabularyIsRight() {
        assertThat(messages(assemble(raw(TAGS, BUSINESS, List.of(block("a = true"))))))
                .containsExactly("INV-1: type mismatch: cannot compare a (integer) with true (boolean)");
        assertThat(messages(assemble(raw(TAGS, BUSINESS, List.of(block("a = true AND b = 1"))))))
                .containsExactly("INV-1: undefined term: b");
    }

    @Test
    void compiledLayerWithUnknownWordsIsNotUsable() {
        assertThat(assemble(raw(TAGS, BUSINESS, List.of(block("b = 1")))).value().specs().getFirst().compiled()).isEmpty();
    }
}
