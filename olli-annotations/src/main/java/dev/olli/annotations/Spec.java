package dev.olli.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Links a test group (TEST-01) or a use case (CODE-01) to its spec.
 * A test group names exactly one spec; a use case may name several.
 * Values must be string literals, because Olli reads them from source.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Spec {
    String[] value();
}
