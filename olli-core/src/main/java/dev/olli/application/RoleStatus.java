package dev.olli.application;

import java.util.Locale;
import java.util.Optional;

/**
 * @param route   empty if the role has no model
 * @param problem why its model cannot be used, empty if it is ready or there is none
 */
public record RoleStatus(ModelRole role, Optional<ModelRoute> route, Optional<String> problem) {

    public boolean ready() {
        return route.isPresent() && problem.isEmpty();
    }

    /** As written in {@code olli.yaml}. */
    public String roleName() {
        return role.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
