package dev.olli.application.port.out;

import dev.olli.application.port.in.LineLink;
import java.util.List;

/**
 * Extension point for v1: finds the assertion and the covered code behind a Then step (ADR 0031).
 * Needs the coverage mapping of CODE-04, so v0 wires an implementation that knows no links.
 */
public interface StepLinks {

    /** @param step index of the Then step in the business layer */
    List<LineLink> of(String specId, int step);
}
