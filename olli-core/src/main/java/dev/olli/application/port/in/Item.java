package dev.olli.application.port.in;

import java.util.List;

/**
 * One result in a column.
 *
 * @param title    for people; the ID is secondary
 * @param specIds  the specs it is linked to; for a spec, itself
 * @param selected whether the user selected it, as opposed to it being the only linked item
 */
public record Item(String id, String title, Health health, List<String> specIds, boolean selected) {
}
