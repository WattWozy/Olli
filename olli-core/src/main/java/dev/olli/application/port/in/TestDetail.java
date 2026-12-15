package dev.olli.application.port.in;

import java.util.List;

/** @param technicalReason why the group needs no spec, or null if it has one */
public record TestDetail(String technicalReason, List<Case> cases, String location, List<String> source) {

    public record Case(String title, int line, boolean active) {
    }
}
