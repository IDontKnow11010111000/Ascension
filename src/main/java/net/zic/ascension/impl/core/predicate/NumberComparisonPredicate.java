package net.zic.ascension.impl.core.predicate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.impl.core.predicate.Operand;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Compares two numeric operands ({@code predicate} and {@code target}, each
 * accepting either a literal
 * JSON number or a {@code NumberPredicate}) using floating-point tolerant
 * equality ({@link #approxEquals}).
 */
@RegisterEcsPredicate
public class NumberComparisonPredicate implements BoolPredicate {

    public enum Operator {
        EQUAL("=="),
        NOT_EQUAL("!="),
        GREATER_THAN(">"),
        GREATER_THAN_OR_EQUAL(">="),
        LESS_THAN("<"),
        LESS_THAN_OR_EQUAL("<=");

        private final String symbol;

        Operator(String symbol) {
            this.symbol = symbol;
        }

        public String symbol() {
            return symbol;
        }

        public static final Codec<Operator> CODEC = Codec.STRING.comapFlatMap(raw -> {
            String normalized = raw.trim().toLowerCase(Locale.ROOT);
            return switch (normalized) {
                case "==", "eq", "equal" -> DataResult.success(EQUAL);
                case "!=", "neq", "not_equal" -> DataResult.success(NOT_EQUAL);
                case ">", "gt", "greater_than" -> DataResult.success(GREATER_THAN);
                case ">=", "gte", "greater_than_or_equal" -> DataResult.success(GREATER_THAN_OR_EQUAL);
                case "<", "lt", "less_than" -> DataResult.success(LESS_THAN);
                case "<=", "lte", "less_than_or_equal" -> DataResult.success(LESS_THAN_OR_EQUAL);
                default -> DataResult.error(() -> "Unknown comparison operator: '" + raw + "'");
            };
        }, Operator::symbol);
    }

    private final Operand predicate;
    private final Operator operator;
    private final Operand target;

    public NumberComparisonPredicate(Operand predicate, Operator operator, Operand target) {
        predicate.validate("predicate");
        target.validate("target");
        this.predicate = predicate;
        this.operator = operator;
        this.target = target;
    }

    public static boolean approxEquals(double a, double b) {
        double diff = Math.abs(a - b);
        return diff <= 1e-12 || diff <= 1e-10 * Math.max(Math.abs(a), Math.abs(b));
    }

    public Operand getPredicate() {
        return predicate;
    }

    public Operator getOperator() {
        return operator;
    }

    public Operand getTarget() {
        return target;
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<NumberComparisonPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        Operand.CODEC.fieldOf("predicate")
                                .forGetter(NumberComparisonPredicate::getPredicate),
                        Operator.CODEC.optionalFieldOf("operator", Operator.GREATER_THAN_OR_EQUAL)
                                .forGetter(NumberComparisonPredicate::getOperator),
                        Operand.CODEC.fieldOf("target")
                                .forGetter(NumberComparisonPredicate::getTarget))
                .apply(instance, NumberComparisonPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("number_comparison");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        double value = predicate.evaluate(source, self);
        double bound = target.evaluate(source, self);
        if (!Double.isFinite(value) || !Double.isFinite(bound)) {
            return false;
        }

        return switch (operator) {
            case EQUAL -> approxEquals(value, bound);
            case NOT_EQUAL -> !approxEquals(value, bound);
            case GREATER_THAN -> value > bound && !approxEquals(value, bound);
            case GREATER_THAN_OR_EQUAL -> value > bound || approxEquals(value, bound);
            case LESS_THAN -> value < bound && !approxEquals(value, bound);
            case LESS_THAN_OR_EQUAL -> value < bound || approxEquals(value, bound);
        };
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>();
        predicate.collectRecheckEvents(events);
        target.collectRecheckEvents(events);
        return events;
    }
}
