package dev.olli.domain.predicate;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record Token(Kind kind, String text, int line) {

    enum Kind { DATE, NUMBER, TEXT, NAME, KEYWORD, SYMBOL, END }

    private static final Pattern TOKEN = Pattern.compile("""
            \\s*(?:(?<DATE>\\d{4}-\\d{2}-\\d{2})\
            |(?<NUMBER>\\d+(?:\\.\\d+)?)\
            |"(?<TEXT>[^"]*)"\
            |(?<KEYWORD>(?:AND|OR|NOT|unchanged|true|false)\\b(?!\\.))\
            |(?<NAME>[A-Za-z_]\\w*(?:\\.[A-Za-z_]\\w*)*)\
            |(?<SYMBOL>!=|<=|>=|\\+=|-=|[=<>+\\-*/(),]))""");
    private static final Kind[] MATCHED = {Kind.DATE, Kind.NUMBER, Kind.TEXT, Kind.KEYWORD, Kind.NAME, Kind.SYMBOL};

    static List<Token> tokenize(List<CompiledLine> lines) {
        List<Token> tokens = new ArrayList<>();
        for (CompiledLine line : lines) {
            String text = line.text().stripTrailing();
            Matcher matcher = TOKEN.matcher(text);
            int position = 0;
            while (position < text.length()) {
                if (!matcher.region(position, text.length()).lookingAt()) {
                    throw new PredicateSyntaxException(line.number(),
                            "unexpected '" + text.substring(position).strip() + "'");
                }
                tokens.add(matched(matcher, line.number()));
                position = matcher.end();
            }
        }
        tokens.add(new Token(Kind.END, "end of clause", lines.getLast().number()));
        return tokens;
    }

    private static Token matched(Matcher matcher, int line) {
        for (Kind kind : MATCHED) {
            String text = matcher.group(kind.name());
            if (text != null) {
                return new Token(kind, text, line);
            }
        }
        throw new IllegalStateException("token pattern matched no group");
    }

    boolean is(String symbolOrKeyword) {
        return (kind == Kind.SYMBOL || kind == Kind.KEYWORD) && text.equals(symbolOrKeyword);
    }
}
