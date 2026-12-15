package dev.olli.domain.predicate;

import dev.olli.domain.glossary.Glossary;
import dev.olli.domain.glossary.GlossaryFunction;
import dev.olli.domain.glossary.Term;
import dev.olli.domain.glossary.TermType;
import dev.olli.domain.predicate.Expression.Arithmetic;
import dev.olli.domain.predicate.Expression.BooleanLiteral;
import dev.olli.domain.predicate.Expression.DateLiteral;
import dev.olli.domain.predicate.Expression.FunctionCall;
import dev.olli.domain.predicate.Expression.NumberLiteral;
import dev.olli.domain.predicate.Expression.Reference;
import dev.olli.domain.predicate.Expression.TextLiteral;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Checks that terms are used according to their glossary type (SPEC-04, ADR 0025).
 * Expects a layer in which {@link Vocabulary} found no problems; that class also covers enums.
 */
public final class TypeChecker {

    /** Constants have no unit, so they fit money as well as plain numbers. */
    private enum Type {
        WHOLE_CONSTANT("number"), CONSTANT("number"), INTEGER("integer"), DECIMAL("decimal"), MONEY("money"),
        DATE("date"), BOOLEAN("boolean"), TEXT("text"), ENUM("enum");

        private final String label;

        Type(String label) {
            this.label = label;
        }

        private boolean isConstant() {
            return this == WHOLE_CONSTANT || this == CONSTANT;
        }

        private boolean isNumeric() {
            return isConstant() || this == INTEGER || this == DECIMAL || this == MONEY;
        }

        private boolean isWhole() {
            return this == WHOLE_CONSTANT || this == INTEGER;
        }

        private static Type of(TermType type) {
            return valueOf(type.name());
        }
    }

    private final Glossary glossary;

    public TypeChecker(Glossary glossary) {
        this.glossary = glossary;
    }

    public List<String> problemsIn(CompiledLayer layer) {
        Set<String> problems = new LinkedHashSet<>();
        check(layer.given(), problems);
        layer.then().forEach(effect -> check(effect, problems));
        return List.copyOf(problems);
    }

    private void check(Condition condition, Set<String> problems) {
        switch (condition) {
            case Condition.And(var left, var right) -> {
                check(left, problems);
                check(right, problems);
            }
            case Condition.Or(var left, var right) -> {
                check(left, problems);
                check(right, problems);
            }
            case Condition.Not(var inner) -> check(inner, problems);
            case Condition.Comparison comparison -> check(comparison, problems);
        }
    }

    private void check(Condition.Comparison comparison, Set<String> problems) {
        Expression left = comparison.left();
        Expression right = comparison.right();
        if (isEnum(left) || isEnum(right)) {
            return;
        }
        Optional<Type> leftType = typeOf(left, problems);
        Optional<Type> rightType = typeOf(right, problems);
        if (leftType.isEmpty() || rightType.isEmpty()) {
            return;
        }
        Type type = leftType.get();
        boolean comparable = type.isNumeric()
                ? combine(type, rightType.get()).isPresent() : type == rightType.get();
        boolean equality = comparison.operator() == ComparisonOperator.EQUAL
                || comparison.operator() == ComparisonOperator.NOT_EQUAL;
        if (!comparable) {
            problems.add("cannot compare " + describe(left, type) + " with " + describe(right, rightType.get()));
        } else if (!equality && (type == Type.BOOLEAN || type == Type.TEXT)) {
            problems.add(describe(left, type) + " can only be compared with = or !=");
        }
    }

    private void check(Effect effect, Set<String> problems) {
        if (!(effect instanceof Effect.Change(var name, var operator, var value))) {
            return;
        }
        Type target = Type.of(glossary.terms().get(name).type());
        if (target == Type.ENUM) {
            return;
        }
        if (operator != ChangeOperator.SET && !target.isNumeric()) {
            problems.add("+= and -= need a number, " + name + " is a " + target.label);
            return;
        }
        typeOf(value, problems).filter(type -> !fits(target, type)).ifPresent(type -> problems.add(
                "cannot set " + name + " (" + target.label + ") to " + describe(value, type)));
    }

    /** The type of an expression, or empty if a problem inside it was reported. */
    private Optional<Type> typeOf(Expression expression, Set<String> problems) {
        Optional<BigDecimal> constant = expression.constant();
        if (constant.isPresent()) {
            return Optional.of(isWhole(constant.get()) ? Type.WHOLE_CONSTANT : Type.CONSTANT);
        }
        return switch (expression) {
            case Reference(var name) -> Optional.of(Type.of(glossary.terms().get(name).type()));
            case FunctionCall call -> typeOfCall(call, problems);
            case Arithmetic arithmetic -> typeOfArithmetic(arithmetic, problems);
            case NumberLiteral number -> throw new IllegalStateException("a number is a constant: " + number);
            case DateLiteral date -> Optional.of(Type.DATE);
            case TextLiteral text -> Optional.of(Type.TEXT);
            case BooleanLiteral bool -> Optional.of(Type.BOOLEAN);
        };
    }

    private Optional<Type> typeOfCall(FunctionCall call, Set<String> problems) {
        GlossaryFunction function = glossary.functions().get(call.name());
        for (int i = 0; i < call.arguments().size(); i++) {
            Expression argument = call.arguments().get(i);
            Type parameter = Type.of(function.parameters().get(i));
            int position = i + 1;
            typeOf(argument, problems).filter(type -> !fits(parameter, type)).ifPresent(type -> problems.add(
                    call.name() + " expects " + parameter.label + " as argument " + position + ", got "
                            + describe(argument, type)));
        }
        return Optional.of(Type.of(function.returns()));
    }

    private Optional<Type> typeOfArithmetic(Arithmetic arithmetic, Set<String> problems) {
        Optional<Type> left = numberType(arithmetic.left(), problems);
        Optional<Type> right = numberType(arithmetic.right(), problems);
        if (left.isEmpty() || right.isEmpty()) {
            return Optional.empty();
        }
        Optional<Type> result = combine(left.get(), right.get());
        if (result.isEmpty()) {
            problems.add("cannot combine " + describe(arithmetic.left(), left.get())
                    + " with " + describe(arithmetic.right(), right.get()));
        }
        return arithmetic.operator() == ArithmeticOperator.DIVIDE
                ? result.map(type -> type == Type.INTEGER ? Type.DECIMAL : type) : result;
    }

    private Optional<Type> numberType(Expression expression, Set<String> problems) {
        Optional<Type> type = typeOf(expression, problems);
        if (type.isPresent() && !type.get().isNumeric()) {
            problems.add("cannot calculate with " + describe(expression, type.get()));
            return Optional.empty();
        }
        return type;
    }

    /** The common type of two numbers. Money mixes with money and constants only. */
    private static Optional<Type> combine(Type left, Type right) {
        if (!right.isNumeric()) {
            return Optional.empty();
        }
        if (left == Type.MONEY || right == Type.MONEY) {
            Type other = left == Type.MONEY ? right : left;
            return other == Type.MONEY || other.isConstant() ? Optional.of(Type.MONEY) : Optional.empty();
        }
        return Optional.of(left.isWhole() && right.isWhole() ? Type.INTEGER : Type.DECIMAL);
    }

    private static boolean fits(Type target, Type value) {
        return switch (target) {
            case INTEGER -> value.isWhole();
            case DECIMAL -> value.isNumeric() && value != Type.MONEY;
            case MONEY -> value == Type.MONEY || value.isConstant();
            default -> target == value;
        };
    }

    private boolean isEnum(Expression expression) {
        // After the vocabulary check, a name that is not a term can only be an enum value.
        if (!(expression instanceof Reference(var name))) {
            return false;
        }
        Term term = glossary.terms().get(name);
        return term == null || term.type() == TermType.ENUM;
    }

    private static boolean isWhole(BigDecimal number) {
        return number.stripTrailingZeros().scale() <= 0;
    }

    private static String describe(Expression expression, Type type) {
        String text = expression.constant().map(BigDecimal::toPlainString).orElseGet(() -> switch (expression) {
            case Reference(var name) -> name;
            case FunctionCall(var name, var arguments) -> name + "(...)";
            case DateLiteral(var value) -> value.toString();
            case TextLiteral(var value) -> '"' + value + '"';
            case BooleanLiteral(var value) -> String.valueOf(value);
            default -> "calculation";
        });
        return text + " (" + type.label + ")";
    }
}
