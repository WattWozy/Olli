package dev.olli.application.port.in;

import java.util.List;

/**
 * @param shown    the item whose detail is open: the selected one, or the only one linked; null if none
 * @param detail   null if no item is shown
 * @param problems what is wrong with the shown item
 */
public record ColumnView<D>(String search, List<Item> items, Item shown, D detail, List<String> problems) {
}
