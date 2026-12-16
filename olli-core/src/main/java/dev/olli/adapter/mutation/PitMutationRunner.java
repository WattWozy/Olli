package dev.olli.adapter.mutation;

import dev.olli.adapter.ProjectCommand;
import dev.olli.adapter.SourceFiles;
import dev.olli.application.port.out.MutationRunner;
import dev.olli.domain.mutation.Mutant;
import dev.olli.domain.mutation.MutationScore;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Runs a configured command per test group and reads the XML report PIT writes (ADR 0037). */
public final class PitMutationRunner implements MutationRunner {

    private static final String REPORT = "mutations.xml";
    /** Faults in code the group does not run, or that the JVM refuses to load, say nothing about its tests. */
    private static final Set<String> NOT_COUNTED = Set.of("NO_COVERAGE", "NON_VIABLE");

    private final ProjectCommand command;
    private final List<Path> codeRoots;

    /** @param command {@code {group}} stands for the test class, {@code {report}} for the directory PIT writes to */
    public PitMutationRunner(Path project, List<String> command, List<Path> codeRoots) {
        this.command = new ProjectCommand(project, command);
        this.codeRoots = List.copyOf(codeRoots);
    }

    @Override
    public Run run(String testGroup) {
        try {
            Path directory = Files.createTempDirectory("olli-mutate");
            try {
                return run(testGroup, directory);
            } finally {
                delete(directory);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Run run(String testGroup, Path directory) throws IOException {
        ProjectCommand.Result result = command.run(Map.of("{group}", testGroup, "{report}", directory.toString()));
        if (!result.succeeded()) {
            return new Run.Failed(result.output());
        }
        List<Path> reports = SourceFiles.find(List.of(directory), REPORT::equals);
        if (reports.size() != 1) {
            return new Run.Failed("the command wrote " + (reports.isEmpty() ? "no " : "more than one ") + REPORT
                    + "; it has to pass {report} to PIT as the report directory, with XML as output format");
        }
        try {
            return new Run.Scored(score(parser().parse(reports.getFirst().toFile()).getElementsByTagName("mutation")));
        } catch (SAXException | NumberFormatException e) {
            return new Run.Failed("cannot read " + REPORT + ": " + e.getMessage());
        }
    }

    private static DocumentBuilder parser() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder parser = factory.newDocumentBuilder();
            parser.setErrorHandler(new DefaultHandler());
            return parser;
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }

    private MutationScore score(NodeList mutations) throws IOException {
        List<Mutant> killed = new ArrayList<>();
        List<Mutant> survivors = new ArrayList<>();
        Map<Path, List<String>> sources = new HashMap<>();
        for (int i = 0; i < mutations.getLength(); i++) {
            Element mutation = (Element) mutations.item(i);
            if (!NOT_COUNTED.contains(mutation.getAttribute("status"))) {
                (Boolean.parseBoolean(mutation.getAttribute("detected")) ? killed : survivors)
                        .add(mutant(mutation, sources));
            }
        }
        survivors.sort(Comparator.comparing(Mutant::file).thenComparing(Mutant::line));
        return new MutationScore(killed, survivors);
    }

    /** @param sources lines of the files read so far */
    private Mutant mutant(Element mutation, Map<Path, List<String>> sources) throws IOException {
        String type = text(mutation, "mutatedClass");
        String packagePath = type.substring(0, Math.max(0, type.lastIndexOf('.'))).replace('.', '/');
        String fileName = text(mutation, "sourceFile");
        int line = Integer.parseInt(text(mutation, "lineNumber"));
        String change = text(mutation, "description");
        String id = Stream.of("mutatedClass", "mutatedMethod", "methodDescription", "mutator", "index", "lineNumber")
                .map(name -> text(mutation, name)).collect(Collectors.joining(" "));
        Optional<Path> file = SourceFiles.sourceOf(codeRoots, packagePath, fileName);
        if (file.isEmpty()) {
            return new Mutant(id, codeRoots.getFirst().resolve(packagePath).resolve(fileName).toString(), line, change, "");
        }
        if (!sources.containsKey(file.get())) {
            sources.put(file.get(), Files.readAllLines(file.get()));
        }
        List<String> lines = sources.get(file.get());
        return new Mutant(id, file.get().toString(), line, change,
                line >= 1 && line <= lines.size() ? lines.get(line - 1).strip() : "");
    }

    private static String text(Element parent, String name) {
        NodeList found = parent.getElementsByTagName(name);
        return found.getLength() == 0 ? "" : found.item(0).getTextContent();
    }

    private static void delete(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
