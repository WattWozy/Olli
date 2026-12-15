package dev.olli.application.port.in;

import java.util.List;

/** @param missing selections that match nothing, for example from an old bookmark */
public record TraceView(ColumnView<SpecDetail> specs, ColumnView<TestDetail> tests, ColumnView<CodeDetail> code,
                        List<Selection> missing) {
}
