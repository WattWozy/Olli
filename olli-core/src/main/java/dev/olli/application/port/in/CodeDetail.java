package dev.olli.application.port.in;

import java.util.List;

/** @param source the whole file */
public record CodeDetail(String location, List<String> source) {
}
