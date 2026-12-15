package dev.olli.application.port.in;

import java.util.List;
import java.util.Map;

/**
 * @param path     selected items in the order they were selected, at most one per column.
 *                 Each column is filtered by the selections made before its own.
 * @param searches search text per column; every word must match
 */
public record TraceQuery(List<Selection> path, Map<Column, String> searches) {
}
