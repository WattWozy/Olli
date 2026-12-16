package dev.olli.adapter.ollama;

import java.util.regex.Pattern;

/** An Ollama model with the digest of its exact version, written {@code name:tag@sha256:digest} (ORC-02). */
record PinnedModel(String name, String digest) {

    private static final String SEPARATOR = "@sha256:";
    private static final Pattern DIGEST = Pattern.compile("[0-9a-f]{64}");

    /** @param digest empty if the model is not pinned */
    static PinnedModel parse(String text) {
        int separator = text.indexOf(SEPARATOR);
        String name = separator < 0 ? text : text.substring(0, separator);
        // Ollama lists a model without a tag under this one.
        String tagged = name.substring(name.lastIndexOf('/') + 1).contains(":") ? name : name + ":latest";
        return new PinnedModel(tagged, separator < 0 ? "" : text.substring(separator + SEPARATOR.length()));
    }

    boolean isPinned() {
        return !digest.isEmpty();
    }

    boolean hasValidDigest() {
        return DIGEST.matcher(digest).matches();
    }

    @Override
    public String toString() {
        return name + SEPARATOR + digest;
    }
}
