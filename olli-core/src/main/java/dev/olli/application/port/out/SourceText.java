package dev.olli.application.port.out;

import java.util.List;

public interface SourceText {

    /** The lines of a file named in a source location, or nothing if it is gone. */
    List<String> linesOf(String file);
}
