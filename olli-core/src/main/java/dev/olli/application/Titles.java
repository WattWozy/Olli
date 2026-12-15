package dev.olli.application;

import java.util.Locale;
import java.util.regex.Pattern;

/** Turns Java names into titles for people: {@code a.LateFeeTest} becomes "Late fee". */
final class Titles {

    private static final Pattern SUFFIX = Pattern.compile("(?<=.)(Tests?|UseCase)$");
    private static final Pattern WORD_START =
            Pattern.compile("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])|_+");

    private Titles() {
    }

    static String of(String name) {
        String simple = SUFFIX.matcher(simpleName(name)).replaceFirst("");
        StringBuilder title = new StringBuilder();
        for (String word : WORD_START.split(simple)) {
            boolean acronym = word.length() > 1 && word.equals(word.toUpperCase(Locale.ROOT));
            title.append(title.isEmpty() ? "" : " ").append(acronym ? word : word.toLowerCase(Locale.ROOT));
        }
        return title.isEmpty() ? simple : Character.toUpperCase(title.charAt(0)) + title.substring(1);
    }

    static String simpleName(String name) {
        return name.substring(name.lastIndexOf('.') + 1);
    }
}
