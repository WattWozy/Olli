package dev.olli.application;

import dev.olli.application.port.in.CodeDetail;
import dev.olli.application.port.in.Column;
import dev.olli.application.port.in.ColumnView;
import dev.olli.application.port.in.Health;
import dev.olli.application.port.in.Item;
import dev.olli.application.port.in.Selection;
import dev.olli.application.port.in.SpecDetail;
import dev.olli.application.port.in.SpecDetail.Step;
import dev.olli.application.port.in.TestDetail;
import dev.olli.application.port.in.TraceQuery;
import dev.olli.application.port.in.TraceView;
import dev.olli.application.port.out.SourceText;
import dev.olli.application.port.out.StepLinks;
import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Severity;
import dev.olli.domain.predicate.Mentions;
import dev.olli.domain.spec.Spec;
import dev.olli.domain.spec.SpecStatus;
import dev.olli.domain.trace.CodeType;
import dev.olli.domain.trace.TestType;
import dev.olli.domain.trace.TraceRow;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** One state of the project, prepared for search and navigation. Immutable, so requests can share it. */
final class TraceIndex {

    /** @param searchText everything the item can be found by, in lower case */
    private record Entry<T>(T value, String id, String title, Health health, List<TraceRow> rows, String searchText) {

        private Item item(boolean selected) {
            return new Item(id, title, health, rows.stream().map(row -> row.spec().id()).toList(), selected);
        }

        private boolean matches(String search) {
            return Arrays.stream(search.toLowerCase(Locale.ROOT).strip().split("\\s+")).allMatch(searchText::contains);
        }
    }

    private final CheckReport report;
    private final SourceText sourceText;
    private final StepLinks stepLinks;
    private final Map<Column, Map<String, Entry<?>>> entries = new EnumMap<>(Column.class);
    private final Map<String, Entry<Spec>> specs;
    private final Map<String, Entry<TestType>> tests;
    private final Map<String, Entry<CodeType>> code;

    TraceIndex(CheckReport report, SourceText sourceText, StepLinks stepLinks) {
        this.report = report;
        this.sourceText = sourceText;
        this.stepLinks = stepLinks;
        var graph = report.graph();
        specs = index(graph.rows().stream().map(this::entry));
        tests = index(Stream.of(graph.rows().stream().flatMap(row -> row.testGroups().stream()),
                graph.technicalTests().stream(), graph.orphanTests().stream())
                .flatMap(Function.identity()).distinct().map(this::entry));
        code = index(Stream.concat(graph.rows().stream().flatMap(row -> row.useCases().stream()),
                graph.orphanUseCases().stream()).distinct().map(this::entry));
        entries.put(Column.SPEC, Map.copyOf(specs));
        entries.put(Column.TEST, Map.copyOf(tests));
        entries.put(Column.CODE, Map.copyOf(code));
    }

    private static <T> Map<String, Entry<T>> index(Stream<Entry<T>> entries) {
        Map<String, Entry<T>> index = new LinkedHashMap<>();
        entries.sorted(Comparator.comparing(Entry<T>::title, String.CASE_INSENSITIVE_ORDER).thenComparing(Entry::id))
                .forEach(entry -> index.putIfAbsent(entry.id(), entry));
        return index;
    }

    CheckReport report() {
        return report;
    }

    /** The item with this ID or name, or null. */
    Selection find(String id) {
        return entries.entrySet().stream().filter(column -> column.getValue().containsKey(id)).findFirst()
                .map(column -> new Selection(column.getKey(), id)).orElse(null);
    }

    TraceView browse(TraceQuery query) {
        List<Selection> path = query.path().stream().filter(this::exists).toList();
        return new TraceView(
                column(Column.SPEC, specs, path, query, this::detail),
                column(Column.TEST, tests, path, query, this::detail),
                column(Column.CODE, code, path, query, this::detail),
                query.path().stream().filter(selection -> !exists(selection)).toList());
    }

    private boolean exists(Selection selection) {
        return entries.get(selection.column()).containsKey(selection.id());
    }

    private <T, D> ColumnView<D> column(Column column, Map<String, Entry<T>> all, List<Selection> path,
                                        TraceQuery query, Function<T, D> detail) {
        List<Selection> before = path.stream().takeWhile(selection -> selection.column() != column).toList();
        Entry<T> selected = path.stream().filter(selection -> selection.column() == column).findFirst()
                .map(selection -> all.get(selection.id())).orElse(null);
        List<Entry<T>> linked = all.values().stream().filter(entry -> before.isEmpty()
                || entry.rows().stream().anyMatch(row -> before.stream().allMatch(step -> rows(step).contains(row))))
                .toList();
        // A single linked item has nothing to choose from, so it opens by itself.
        Entry<T> shown = selected == null && !before.isEmpty() && linked.size() == 1 ? linked.getFirst() : selected;
        String search = query.searches().getOrDefault(column, "");
        return new ColumnView<>(search,
                linked.stream().filter(entry -> entry.matches(search)).map(entry -> entry.item(entry == selected)).toList(),
                shown == null ? null : shown.item(shown == selected),
                shown == null ? null : detail.apply(shown.value()),
                shown == null ? List.of() : findingsAbout(shown.id()).map(Finding::message).toList());
    }

    private List<TraceRow> rows(Selection selection) {
        return entries.get(selection.column()).get(selection.id()).rows();
    }

    private Stream<Finding> findingsAbout(String id) {
        return report.findings().stream().filter(finding -> finding.subjects().contains(id));
    }

    private Entry<Spec> entry(TraceRow row) {
        Spec spec = row.spec();
        List<String> words = new ArrayList<>(List.of(spec.id(), spec.title()));
        words.addAll(spec.business().given());
        words.addAll(spec.business().when());
        words.addAll(spec.business().then());
        spec.compiled().ifPresent(layer ->
                words.addAll(Mentions.in(layer, report.glossaries().get(spec.context()))));
        Health health = findingsAbout(spec.id()).anyMatch(finding -> finding.severity() != Severity.HINT)
                ? Health.PROBLEM : spec.status() == SpecStatus.APPROVED ? Health.OK : Health.INACTIVE;
        return new Entry<>(spec, spec.id(), spec.title(), health, List.of(row), searchText(words));
    }

    private Entry<TestType> entry(TestType test) {
        List<TraceRow> rows = report.graph().rows().stream().filter(row -> row.testGroups().contains(test)).toList();
        List<String> names = new ArrayList<>(List.of(test.name()));
        test.cases().forEach(testCase -> names.add(testCase.name()));
        return new Entry<>(test, test.name(), Titles.of(test.name()), health(test.name(), rows), rows, nameText(names));
    }

    private Entry<CodeType> entry(CodeType type) {
        List<TraceRow> rows = report.graph().rows().stream().filter(row -> row.useCases().contains(type)).toList();
        List<String> names = new ArrayList<>(List.of(type.name()));
        names.addAll(type.methods());
        return new Entry<>(type, type.name(), Titles.of(type.name()), health(type.name(), rows), rows, nameText(names));
    }

    private Health health(String name, List<TraceRow> rows) {
        if (findingsAbout(name).anyMatch(Finding::isError)) {
            return Health.PROBLEM;
        }
        boolean inactive = !rows.isEmpty()
                && rows.stream().noneMatch(row -> row.spec().status() == SpecStatus.APPROVED);
        return inactive ? Health.INACTIVE : Health.OK;
    }

    /** Names can be found as written in code and as shown to people. */
    private static String nameText(List<String> names) {
        return searchText(names.stream().flatMap(name -> Stream.of(Titles.simpleName(name), Titles.of(name))).toList());
    }

    private static String searchText(List<String> words) {
        return String.join("\n", words).toLowerCase(Locale.ROOT);
    }

    private SpecDetail detail(Spec spec) {
        List<String> then = spec.business().then();
        return new SpecDetail(spec.status().label(), spec.context(), spec.owner(), spec.source(),
                spec.location().toString(), spec.business().given(), spec.business().when(),
                IntStream.range(0, then.size())
                        .mapToObj(step -> new Step(then.get(step), stepLinks.of(spec.id(), step))).toList());
    }

    private TestDetail detail(TestType test) {
        return new TestDetail(test.technicalReason().orElse(null),
                test.cases().stream().map(testCase ->
                        new TestDetail.Case(Titles.of(testCase.name()), testCase.line(), testCase.active())).toList(),
                test.location().toString(), sourceText.linesOf(test.location().file()));
    }

    private CodeDetail detail(CodeType type) {
        return new CodeDetail(type.location().toString(), sourceText.linesOf(type.location().file()));
    }
}
