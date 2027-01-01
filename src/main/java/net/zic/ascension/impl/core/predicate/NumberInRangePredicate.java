package net.zic.ascension.impl.core.predicate;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

@RegisterEcsPredicate
public class NumberInRangePredicate implements BoolPredicate {
    private final Operand predicate;
    private final Optional<Operand> min;
    private final Optional<Operand> max;

    public NumberInRangePredicate(Operand predicate, Optional<Operand> min, Optional<Operand> max) {
        predicate.validate("predicate");
        min.ifPresent(m -> m.validate("min"));
        max.ifPresent(m -> m.validate("max"));
        this.predicate = predicate;
        this.min = min;
        this.max = max;
    }

    public Operand getPredicate() {
        return predicate;
    }

    public Optional<Operand> getMin() {
        return min;
    }

    public Optional<Operand> getMax() {
        return max;
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<NumberInRangePredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        Operand.CODEC.fieldOf("predicate")
                                .forGetter(NumberInRangePredicate::getPredicate),
                        Operand.CODEC.optionalFieldOf("min")
                                .forGetter(NumberInRangePredicate::getMin),
                        Operand.CODEC.optionalFieldOf("max")
                                .forGetter(NumberInRangePredicate::getMax))
                .apply(instance, NumberInRangePredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("number_in_range");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        double value = predicate.evaluate(source, self);
        if (!Double.isFinite(value)) {
            return false;
        }
        if (min.isPresent()) {
            double lower = min.get().evaluate(source, self);
            if (!Double.isFinite(lower) || (value < lower && !NumberComparisonPredicate.approxEquals(value, lower))) {
                return false;
            }
        }
        if (max.isPresent()) {
            double upper = max.get().evaluate(source, self);
            if (!Double.isFinite(upper) || (value > upper && !NumberComparisonPredicate.approxEquals(value, upper))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>();
        predicate.collectRecheckEvents(events);
        min.ifPresent(m -> m.collectRecheckEvents(events));
        max.ifPresent(m -> m.collectRecheckEvents(events));
        return events;
    }
}
