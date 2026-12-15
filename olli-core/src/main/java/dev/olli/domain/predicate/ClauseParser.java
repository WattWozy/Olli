package dev.olli.domain.predicate;

import dev.olli.domain.predicate.Expression.Arithmetic;
import dev.olli.domain.predicate.Expression.BooleanLiteral;
import dev.olli.domain.predicate.Expression.DateLiteral;
import dev.olli.domain.predicate.Expression.FunctionCall;
import dev.olli.domain.predicate.Expression.NumberLiteral;
import dev.olli.domain.predicate.Expression.Reference;
import dev.olli.domain.predicate.Expression.TextLiteral;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Recursive-descent parser for one Given, When or Then clause (ADR 0014). */
final class ClauseParser {

    private final List<Token> tokens;
    private int position;

    ClauseParser(List<CompiledLine> lines) {
        this.tokens = Token.tokenize(lines);
    }

    Condition parseCondition() {
        Condition condition = or();
        expectEnd();
        return condition;
    }

    String parseEvent() {
        String event = name();
        expectEnd();
        return event;
    }

    List<Effect> parseEffects() {
        List<Effect> effects = new ArrayList<>();
        do {
            effects.add(effect());
        } while (accept("AND"));
        expectEnd();
        return List.copyOf(effects);
    }

    private Effect effect() {
        String target = name();
        if (accept("unchanged")) {
            return new Effect.Unchanged(target);
        }
        ChangeOperator operator;
        if (accept("=")) {
            operator = ChangeOperator.SET;
        } else if (accept("+=")) {
            operator = ChangeOperator.ADD;
        } else if (accept("-=")) {
            operator = ChangeOperator.SUBTRACT;
        } else {
            throw unexpected("=, +=, -= or unchanged");
        }
        return new Effect.Change(target, operator, sum());
    }

    private Condition or() {
        Condition left = and();
        while (accept("OR")) {
            left = new Condition.Or(left, and());
        }
        return left;
    }

    private Condition and() {
        Condition left = not();
        while (accept("AND")) {
            left = new Condition.And(left, not());
        }
        return left;
    }

    private Condition not() {
        if (accept("NOT")) {
            return new Condition.Not(not());
        }
        if (peek().is("(") && groupsACondition()) {
            expect("(");
            Condition condition = or();
            expect(")");
            return condition;
        }
        return comparison();
    }

    /** A parenthesis opens a condition if a comparison occurs before it closes, otherwise it is arithmetic. */
    private boolean groupsACondition() {
        int depth = 0;
        for (Token token : tokens.subList(position, tokens.size())) {
            if (token.is("(")) {
                depth++;
            } else if (token.is(")") && --depth == 0) {
                return false;
            } else if (token.kind() == Token.Kind.SYMBOL && ComparisonOperator.of(token.text()).isPresent()) {
                return true;
            }
        }
        return false;
    }

    private Condition comparison() {
        Expression left = sum();
        ComparisonOperator operator = ComparisonOperator.of(peek().text())
                .filter(found -> peek().kind() == Token.Kind.SYMBOL)
                .orElseThrow(() -> unexpected("a comparison"));
        position++;
        return new Condition.Comparison(left, operator, sum());
    }

    private Expression sum() {
        Expression left = product();
        while (true) {
            if (accept("+")) {
                left = new Arithmetic(ArithmeticOperator.ADD, left, product());
            } else if (accept("-")) {
                left = new Arithmetic(ArithmeticOperator.SUBTRACT, left, product());
            } else {
                return left;
            }
        }
    }

    private Expression product() {
        Expression left = unary();
        while (true) {
            int line = peek().line();
            if (accept("*")) {
                Expression right = unary();
                if (left.constant().isEmpty() && right.constant().isEmpty()) {
                    throw new PredicateSyntaxException(line, "at most one factor may contain a term");
                }
                left = new Arithmetic(ArithmeticOperator.MULTIPLY, left, right);
            } else if (accept("/")) {
                Expression right = unary();
                if (right.constant().filter(divisor -> divisor.signum() != 0).isEmpty()) {
                    throw new PredicateSyntaxException(line, "a divisor must be a constant other than zero");
                }
                left = new Arithmetic(ArithmeticOperator.DIVIDE, left, right);
            } else {
                return left;
            }
        }
    }

    private Expression unary() {
        if (!accept("-")) {
            return atom();
        }
        Expression operand = unary();
        return operand instanceof NumberLiteral(var value)
                ? new NumberLiteral(value.negate())
                : new Arithmetic(ArithmeticOperator.SUBTRACT, new NumberLiteral(BigDecimal.ZERO), operand);
    }

    private Expression atom() {
        if (accept("(")) {
            Expression expression = sum();
            expect(")");
            return expression;
        }
        if (accept("true")) {
            return new BooleanLiteral(true);
        }
        if (accept("false")) {
            return new BooleanLiteral(false);
        }
        Token token = peek();
        return switch (token.kind()) {
            case NUMBER -> {
                position++;
                yield new NumberLiteral(new BigDecimal(token.text()));
            }
            case TEXT -> {
                position++;
                yield new TextLiteral(token.text());
            }
            case DATE -> {
                position++;
                yield date(token);
            }
            case NAME -> {
                position++;
                yield accept("(") ? new FunctionCall(token.text(), arguments()) : new Reference(token.text());
            }
            default -> throw unexpected("a value");
        };
    }

    private static DateLiteral date(Token token) {
        try {
            return new DateLiteral(LocalDate.parse(token.text()));
        } catch (DateTimeException e) {
            throw new PredicateSyntaxException(token.line(), "invalid date " + token.text());
        }
    }

    private List<Expression> arguments() {
        List<Expression> arguments = new ArrayList<>();
        if (accept(")")) {
            return arguments;
        }
        do {
            arguments.add(sum());
        } while (accept(","));
        expect(")");
        return List.copyOf(arguments);
    }

    private String name() {
        if (peek().kind() != Token.Kind.NAME) {
            throw unexpected("a name");
        }
        return tokens.get(position++).text();
    }

    private Token peek() {
        return tokens.get(position);
    }

    private boolean accept(String text) {
        if (peek().is(text)) {
            position++;
            return true;
        }
        return false;
    }

    private void expect(String text) {
        if (!accept(text)) {
            throw unexpected("'" + text + "'");
        }
    }

    private void expectEnd() {
        if (peek().kind() != Token.Kind.END) {
            throw unexpected("the clause to end");
        }
    }

    private PredicateSyntaxException unexpected(String expected) {
        return new PredicateSyntaxException(peek().line(),
                "unexpected '" + peek().text() + "', expected " + expected);
    }
}
