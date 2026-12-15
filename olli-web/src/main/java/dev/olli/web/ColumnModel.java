package dev.olli.web;

import dev.olli.application.port.in.Column;
import dev.olli.application.port.in.ColumnView;

/** A column with its labels, so that one template can render all three. */
public record ColumnModel(String name, String heading, String searchName, String placeholder, String empty,
                          Column column, ColumnView<?> view) {

    static ColumnModel of(Column column, ColumnView<?> view) {
        return switch (column) {
            case SPEC -> model(column, view, "Spec", "Search rules and business words", "specs");
            case TEST -> model(column, view, "Tests", "Search test groups and cases", "tests");
            case CODE -> model(column, view, "Code", "Search use cases and methods", "use cases");
        };
    }

    private static ColumnModel model(Column column, ColumnView<?> view, String heading, String placeholder,
                                     String plural) {
        String empty = view.search().isEmpty() ? "No linked " + plural : "No " + plural + " match";
        return new ColumnModel(ViewState.name(column), heading, ViewState.searchName(column), placeholder, empty,
                column, view);
    }
}
