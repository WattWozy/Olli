package dev.olli.web;

import dev.olli.application.port.in.Column;
import dev.olli.application.port.in.Selection;
import dev.olli.application.port.in.TraceQuery;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.web.util.UriUtils;

/**
 * Everything the page shows, as kept in its URL: {@code /?select=code:a.B&select=spec:INV-1&specs=paid}.
 * Selections stay in the order they were made (ADR 0030).
 */
public record ViewState(List<Selection> path, Map<Column, String> searches) {

    /** Unreadable selections are dropped, because the URL may have been edited or cut off. */
    static ViewState parse(List<String> select, String specs, String tests, String code) {
        List<Selection> path = new ArrayList<>();
        for (String text : select) {
            int colon = text.indexOf(':');
            for (Column column : Column.values()) {
                if (colon > 0 && colon < text.length() - 1 && name(column).equals(text.substring(0, colon))
                        && path.stream().noneMatch(selection -> selection.column() == column)) {
                    path.add(new Selection(column, text.substring(colon + 1)));
                }
            }
        }
        Map<Column, String> searches = new EnumMap<>(Column.class);
        searches.put(Column.SPEC, specs.strip());
        searches.put(Column.TEST, tests.strip());
        searches.put(Column.CODE, code.strip());
        return new ViewState(List.copyOf(path), searches);
    }

    static String name(Column column) {
        return column.name().toLowerCase(Locale.ROOT);
    }

    /** The name of a column's search field and URL parameter. */
    static String searchName(Column column) {
        return switch (column) {
            case SPEC -> "specs";
            case TEST -> "tests";
            case CODE -> "code";
        };
    }

    /** Later selections depended on the one being changed, so they go. Selecting an item twice deselects it. */
    public ViewState select(Column column, String id) {
        Selection selection = new Selection(column, id);
        List<Selection> next = new ArrayList<>(
                path.stream().takeWhile(earlier -> earlier.column() != column).toList());
        if (!path.contains(selection)) {
            next.add(selection);
        }
        return new ViewState(List.copyOf(next), searches);
    }

    /** The same searches with nothing selected. */
    public ViewState cleared() {
        return new ViewState(List.of(), searches);
    }

    public String url() {
        List<String> parameters = new ArrayList<>();
        path.forEach(selection -> parameters.add("select=" + text(selection)));
        searches.forEach((column, search) -> {
            if (!search.isEmpty()) {
                parameters.add(searchName(column) + "=" + UriUtils.encode(search, "UTF-8"));
            }
        });
        return parameters.isEmpty() ? "/" : "/?" + String.join("&", parameters);
    }

    private static String text(Selection selection) {
        return name(selection.column()) + ":" + UriUtils.encode(selection.id(), "UTF-8");
    }

    /** The selections as sent by the search form. */
    public List<String> selectParameters() {
        return path.stream().map(selection -> name(selection.column()) + ":" + selection.id()).toList();
    }

    /** The leftmost of the two columns a narrow screen shows: it follows the last selection to the right. */
    public int slide() {
        return path.isEmpty() || path.getLast().column() == Column.SPEC ? 0 : 1;
    }

    TraceQuery query() {
        return new TraceQuery(path, searches);
    }
}
