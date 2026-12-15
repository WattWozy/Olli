package dev.olli.domain.spec;

import java.util.List;
import java.util.Set;

/**
 * @param specs    specs with complete metadata
 * @param knownIds every ID in use, so that links to a broken spec are not also reported as unknown
 */
public record SpecSet(List<Spec> specs, Set<String> knownIds) {
}
