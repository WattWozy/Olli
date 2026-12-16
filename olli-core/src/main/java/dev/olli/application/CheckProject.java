package dev.olli.application;

import dev.olli.application.port.out.CoverageSource;
import dev.olli.application.port.out.DeclaredLinkSource;
import dev.olli.application.port.out.GlossarySource;
import dev.olli.application.port.out.MutationSource;
import dev.olli.application.port.out.SpecSource;
import dev.olli.domain.coverage.CoverageLinker;
import dev.olli.domain.finding.Finding;
import dev.olli.domain.finding.Outcome;
import dev.olli.domain.glossary.GlossaryAssembler;
import dev.olli.domain.mutation.MutationGate;
import dev.olli.domain.spec.SpecAssembler;
import dev.olli.domain.trace.TraceAssembler;
import dev.olli.domain.verification.SpecVerifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Rebuilds the trace graph from the project's files and checks every rule (SPEC-01 to SPEC-07, REL-03, CODE-04 to CODE-06, TEST-06, NFR-03). */
public final class CheckProject {

    private final GlossarySource glossarySource;
    private final SpecSource specSource;
    private final DeclaredLinkSource linkSource;
    private final CoverageSource coverageSource;
    private final MutationSource mutationSource;
    private final MutationGate mutationGate;

    public CheckProject(GlossarySource glossarySource, SpecSource specSource, DeclaredLinkSource linkSource,
                        CoverageSource coverageSource, MutationSource mutationSource, MutationGate mutationGate) {
        this.glossarySource = glossarySource;
        this.specSource = specSource;
        this.linkSource = linkSource;
        this.coverageSource = coverageSource;
        this.mutationSource = mutationSource;
        this.mutationGate = mutationGate;
    }

    public CheckReport check() {
        List<Finding> findings = new ArrayList<>();
        var glossaries = collect(GlossaryAssembler.assemble(collect(glossarySource.load(), findings)), findings);
        var specs = collect(SpecAssembler.assemble(collect(specSource.load(), findings), glossaries), findings);
        findings.addAll(SpecVerifier.verify(specs.specs(), glossaries));
        var declared = collect(TraceAssembler.assemble(specs, collect(linkSource.load(), findings)), findings);
        var covered = collect(CoverageLinker.link(declared, coverageSource.load(), List.copyOf(findings)), findings);
        var graph = collect(mutationGate.apply(covered, mutationSource.load()), findings);
        findings.sort(Comparator.comparing(Finding::severity));
        return new CheckReport(graph, glossaries, List.copyOf(findings));
    }

    private static <T> T collect(Outcome<T> outcome, List<Finding> findings) {
        findings.addAll(outcome.findings());
        return outcome.value();
    }
}
