package net.zic.ascension.impl.core.predicate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.NumberPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Applies unary, binary, or variadic list math operations to
 * {@link NumberPredicate} or literal numeric operands.
 * Every operand field ({@code predicate}, {@code right}, and elements of
 * {@code predicates}) accepts either a JSON number or a {@link NumberPredicate}
 * object.
 */
@RegisterEcsPredicate
public class NumberFunctionPredicate implements NumberPredicate {

    public enum Operation {
        ADD("add", Mode.VARIADIC_OR_BINARY),
        MULTIPLY("multiply", Mode.VARIADIC_OR_BINARY),
        MIN("min", Mode.VARIADIC_OR_BINARY),
        MAX("max", Mode.VARIADIC_OR_BINARY),
        SUBTRACT("subtract", Mode.BINARY),
        DIVIDE("divide", Mode.BINARY),
        MOD("mod", Mode.BINARY),
        POW("pow", Mode.BINARY),
        LOG("log", Mode.BINARY),
        CLAMP("clamp", Mode.UNARY),
        LERP("lerp", Mode.UNARY),
        SMOOTHSTEP("smoothstep", Mode.UNARY),
        NEGATE("negate", Mode.UNARY),
        INVERSE("inverse", Mode.UNARY),
        ABS("abs", Mode.UNARY),
        SIGN("sign", Mode.UNARY),
        FLOOR("floor", Mode.UNARY),
        CEIL("ceil", Mode.UNARY),
        ROUND("round", Mode.UNARY),
        SQRT("sqrt", Mode.UNARY),
        LN("ln", Mode.UNARY),
        EXP("exp", Mode.UNARY),
        STEP("step", Mode.UNARY);

        enum Mode {
            UNARY,
            BINARY,
            VARIADIC_OR_BINARY
        }

        private final String serializedName;
        private final Mode mode;

        Operation(String serializedName, Mode mode) {
            this.serializedName = serializedName;
            this.mode = mode;
        }

        public String serializedName() {
            return serializedName;
        }

        public static final Codec<Operation> CODEC = Codec.STRING.comapFlatMap(raw -> {
            String normalized = raw.trim().toLowerCase(Locale.ROOT);
            return switch (normalized) {
                case "add", "sum", "+" -> DataResult.success(ADD);
                case "multiply", "product", "mul", "*" -> DataResult.success(MULTIPLY);
                case "min" -> DataResult.success(MIN);
                case "max" -> DataResult.success(MAX);
                case "subtract", "sub", "-" -> DataResult.success(SUBTRACT);
                case "divide", "div", "/" -> DataResult.success(DIVIDE);
                case "mod", "modulo", "%" -> DataResult.success(MOD);
                case "pow", "power", "^" -> DataResult.success(POW);
                case "log" -> DataResult.success(LOG);
                case "clamp" -> DataResult.success(CLAMP);
                case "lerp" -> DataResult.success(LERP);
                case "smoothstep" -> DataResult.success(SMOOTHSTEP);
                case "negate", "neg" -> DataResult.success(NEGATE);
                case "inverse", "inv" -> DataResult.success(INVERSE);
                case "abs" -> DataResult.success(ABS);
                case "sign", "signum" -> DataResult.success(SIGN);
                case "floor" -> DataResult.success(FLOOR);
                case "ceil" -> DataResult.success(CEIL);
                case "round" -> DataResult.success(ROUND);
                case "sqrt" -> DataResult.success(SQRT);
                case "ln" -> DataResult.success(LN);
                case "exp" -> DataResult.success(EXP);
                case "step" -> DataResult.success(STEP);
                default -> DataResult.error(() -> "Unknown NumberFunctionPredicate operation: '" + raw + "'");
            };
        }, Operation::serializedName);
    }

    private final Operation op;
    private final Optional<Operand> predicate;
    private final Optional<List<Operand>> predicates;
    private final Optional<Operand> right;
    private final Optional<Double> min;
    private final Optional<Double> max;

    public NumberFunctionPredicate(
            Operation op,
            Optional<Operand> predicate,
            Optional<List<Operand>> predicates,
            Optional<Operand> right,
            Optional<Double> min,
            Optional<Double> max) {
        this.op = op;
        this.predicate = predicate;
        this.predicates = predicates.map(List::copyOf);
        this.right = right;
        this.min = min;
        this.max = max;

        validate();
    }

    private void validate() {
        predicate.ifPresent(p -> p.validate("predicate"));
        predicates.ifPresent(list -> list.forEach(p -> p.validate("predicates")));
        right.ifPresent(r -> r.validate("right"));

        boolean hasList = predicates.isPresent() && !predicates.get().isEmpty();
        if (op.mode == Operation.Mode.UNARY && predicate.isEmpty()) {
            AscensionCraft.LOGGER.error(
                    "NumberFunctionPredicate unary op '{}' requires 'predicate' (will evaluate to 0.0).",
                    op.serializedName());
        } else if (op.mode == Operation.Mode.BINARY && (predicate.isEmpty() || right.isEmpty())) {
            AscensionCraft.LOGGER.error(
                    "NumberFunctionPredicate binary op '{}' requires 'predicate' and 'right' (will evaluate to 0.0).",
                    op.serializedName());
        } else if (op.mode == Operation.Mode.VARIADIC_OR_BINARY && !hasList && predicate.isEmpty()) {
            AscensionCraft.LOGGER.error(
                    "NumberFunctionPredicate op '{}' requires either 'predicates' list or 'predicate' (will evaluate to 0.0).",
                    op.serializedName());
        }

        if (op == Operation.CLAMP && min.isPresent() && max.isPresent() && min.get() > max.get()) {
            AscensionCraft.LOGGER.error(
                    "NumberFunctionPredicate min ({}) is greater than max ({}); bounds will be swapped at runtime.",
                    min.get(),
                    max.get());
        }
    }

    public Operation getOp() {
        return op;
    }

    public Optional<Operand> getPredicate() {
        return predicate;
    }

    public Optional<List<Operand>> getPredicates() {
        return predicates;
    }

    public Optional<Operand> getRight() {
        return right;
    }

    public Optional<Double> getMin() {
        return min;
    }

    public Optional<Double> getMax() {
        return max;
    }

    @Override
    public MapCodec<? extends NumberPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<NumberFunctionPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        Operation.CODEC.fieldOf("op")
                                .forGetter(NumberFunctionPredicate::getOp),
                        Operand.CODEC.optionalFieldOf("predicate")
                                .forGetter(NumberFunctionPredicate::getPredicate),
                        Operand.CODEC.listOf().optionalFieldOf("predicates")
                                .forGetter(NumberFunctionPredicate::getPredicates),
                        Operand.CODEC.optionalFieldOf("right")
                                .forGetter(NumberFunctionPredicate::getRight),
                        Codec.DOUBLE.optionalFieldOf("min")
                                .forGetter(NumberFunctionPredicate::getMin),
                        Codec.DOUBLE.optionalFieldOf("max")
                                .forGetter(NumberFunctionPredicate::getMax))
                .apply(instance, NumberFunctionPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("number_function");
    }

    private List<Double> collectOperands(OriginSource source, EcsEntityInstance self) {
        List<Double> values = new ArrayList<>();
        predicate.ifPresent(p -> values.add(p.evaluate(source, self)));
        predicates.ifPresent(list -> {
            for (Operand p : list) {
                values.add(p.evaluate(source, self));
            }
        });
        right.ifPresent(r -> values.add(r.evaluate(source, self)));
        return values;
    }

    @Override
    public Number check(OriginSource source, EcsEntityInstance self) {
        return switch (op) {
            case ADD -> {
                List<Double> vals = collectOperands(source, self);
                if (vals.isEmpty())
                    yield 0.0D;
                double sum = 0.0D;
                for (double v : vals)
                    sum += v;
                yield sum;
            }
            case MULTIPLY -> {
                List<Double> vals = collectOperands(source, self);
                if (vals.isEmpty())
                    yield 0.0D;
                double prod = 1.0D;
                for (double v : vals)
                    prod *= v;
                yield prod;
            }
            case MIN -> {
                List<Double> vals = collectOperands(source, self);
                if (vals.isEmpty())
                    yield 0.0D;
                double best = Double.POSITIVE_INFINITY;
                for (double v : vals)
                    best = Math.min(best, v);
                yield best;
            }
            case MAX -> {
                List<Double> vals = collectOperands(source, self);
                if (vals.isEmpty())
                    yield 0.0D;
                double best = Double.NEGATIVE_INFINITY;
                for (double v : vals)
                    best = Math.max(best, v);
                yield best;
            }
            case SUBTRACT -> {
                if (predicate.isEmpty() || right.isEmpty())
                    yield 0.0D;
                yield predicate.get().evaluate(source, self) - right.get().evaluate(source, self);
            }
            case DIVIDE -> {
                if (predicate.isEmpty() || right.isEmpty())
                    yield 0.0D;
                double denom = right.get().evaluate(source, self);
                if (Math.abs(denom) <= 1e-12)
                    yield 0.0D;
                yield predicate.get().evaluate(source, self) / denom;
            }
            case MOD -> {
                if (predicate.isEmpty() || right.isEmpty())
                    yield 0.0D;
                double denom = right.get().evaluate(source, self);
                if (Math.abs(denom) <= 1e-12)
                    yield 0.0D;
                double res = predicate.get().evaluate(source, self) % denom;
                yield Double.isFinite(res) ? res : 0.0D;
            }
            case POW -> {
                if (predicate.isEmpty() || right.isEmpty())
                    yield 0.0D;
                double res = Math.pow(predicate.get().evaluate(source, self), right.get().evaluate(source, self));
                yield Double.isFinite(res) ? res : 0.0D;
            }
            case LOG -> {
                if (predicate.isEmpty() || right.isEmpty())
                    yield 0.0D;
                double value = predicate.get().evaluate(source, self);
                double base = right.get().evaluate(source, self);
                if (value <= 0.0D || base <= 0.0D || NumberComparisonPredicate.approxEquals(base, 1.0D))
                    yield 0.0D;
                double res = Math.log(value) / Math.log(base);
                yield Double.isFinite(res) ? res : 0.0D;
            }
            case CLAMP -> {
                if (predicate.isEmpty())
                    yield 0.0D;
                double a = predicate.get().evaluate(source, self);
                double rawMin = min.orElse(Double.NEGATIVE_INFINITY);
                double rawMax = max.orElse(Double.POSITIVE_INFINITY);
                if (rawMin == 0.0D)
                    rawMin = 0.0D;
                if (rawMax == 0.0D)
                    rawMax = 0.0D;
                double lower = Math.min(rawMin, rawMax);
                double upper = Math.max(rawMin, rawMax);
                yield Math.max(lower, Math.min(upper, a));
            }
            case LERP -> {
                if (predicate.isEmpty())
                    yield 0.0D;
                double t = Math.max(0.0D, Math.min(1.0D, predicate.get().evaluate(source, self)));
                double start = min.orElse(0.0D);
                double end = max.orElse(1.0D);
                yield start + (end - start) * t;
            }
            case SMOOTHSTEP -> {
                if (predicate.isEmpty())
                    yield 0.0D;
                double x = predicate.get().evaluate(source, self);
                double edge0 = min.orElse(0.0D);
                double edge1 = max.orElse(1.0D);
                if (NumberComparisonPredicate.approxEquals(edge0, edge1))
                    yield x >= edge1 ? 1.0D : 0.0D;
                double t = Math.max(0.0D, Math.min(1.0D, (x - edge0) / (edge1 - edge0)));
                yield t * t * (3.0D - 2.0D * t);
            }
            case NEGATE -> predicate.map(p -> -p.evaluate(source, self)).orElse(0.0D);
            case INVERSE -> {
                if (predicate.isEmpty())
                    yield 0.0D;
                double a = predicate.get().evaluate(source, self);
                yield Math.abs(a) <= 1e-12 ? 0.0D : 1.0D / a;
            }
            case ABS -> predicate.map(p -> Math.abs(p.evaluate(source, self))).orElse(0.0D);
            case SIGN -> {
                if (predicate.isEmpty())
                    yield 0.0D;
                double a = predicate.get().evaluate(source, self);
                yield NumberComparisonPredicate.approxEquals(a, 0.0D) ? 0.0D : Math.signum(a);
            }
            case FLOOR -> predicate.map(p -> Math.floor(p.evaluate(source, self))).orElse(0.0D);
            case CEIL -> predicate.map(p -> Math.ceil(p.evaluate(source, self))).orElse(0.0D);
            case ROUND -> predicate.map(p -> (double) Math.round(p.evaluate(source, self))).orElse(0.0D);
            case SQRT -> predicate.map(p -> Math.sqrt(Math.max(0.0D, p.evaluate(source, self)))).orElse(0.0D);
            case LN -> {
                if (predicate.isEmpty())
                    yield 0.0D;
                double a = predicate.get().evaluate(source, self);
                if (a <= 0.0D)
                    yield 0.0D;
                double res = Math.log(a);
                yield Double.isFinite(res) ? res : 0.0D;
            }
            case EXP -> {
                if (predicate.isEmpty())
                    yield 0.0D;
                double res = Math.exp(predicate.get().evaluate(source, self));
                yield Double.isFinite(res) ? res : 0.0D;
            }
            case STEP -> {
                if (predicate.isEmpty())
                    yield 0.0D;
                double a = predicate.get().evaluate(source, self);
                double threshold = min.orElse(1.0D);
                yield (a > threshold || NumberComparisonPredicate.approxEquals(a, threshold)) ? 1.0D : 0.0D;
            }
        };
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>();
        predicate.ifPresent(p -> p.collectRecheckEvents(events));
        predicates.ifPresent(list -> list.forEach(p -> p.collectRecheckEvents(events)));
        right.ifPresent(r -> r.collectRecheckEvents(events));
        return events;
    }
}
