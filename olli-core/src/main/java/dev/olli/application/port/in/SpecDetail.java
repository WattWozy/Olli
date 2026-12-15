package dev.olli.application.port.in;

import java.util.List;

/** The business layer and metadata of a spec. Predicates are left out: people never need to read them (SPEC-03). */
public record SpecDetail(String status, String context, String owner, String source, String location,
                         List<String> given, List<String> when, List<Step> then) {

    /** @param links lines that verify or implement this step; empty until coverage is mapped (CODE-04) */
    public record Step(String text, List<LineLink> links) {
    }
}
