package net.zic.ascension.impl.core.predicate;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Evaluates {@code condition}: if true, returns the result of {@code then};
 * otherwise {@code else}.
 */
@RegisterEcsPredicate
public class ConditionalBoolPredicate implements BoolPredicate {

    private final EcsPredicate condition;
    private final EcsPredicate thenPredicate;
    private final EcsPredicate elsePredicate;

    public ConditionalBoolPredicate(EcsPredicate condition, EcsPredicate thenPredicate, EcsPredicate elsePredicate) {
        validateBool(condition, "condition");
        validateBool(thenPredicate, "then");
        validateBool(elsePredicate, "else");
        this.condition = condition;
        this.thenPredicate = thenPredicate;
        this.elsePredicate = elsePredicate;
    }

    private void validateBool(EcsPredicate pred, String fieldName) {
        if (!(pred instanceof BoolPredicate)) {
            AscensionCraft.LOGGER.error(
                    "ConditionalBoolPredicate '{}' should be a BoolPredicate, but received: {} (will evaluate to false)",
                    fieldName,
                    pred.identifier());
        }
    }

    public EcsPredicate getCondition() {
        return condition;
    }

    public EcsPredicate getThenPredicate() {
        return thenPredicate;
    }

    public EcsPredicate getElsePredicate() {
        return elsePredicate;
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<ConditionalBoolPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        EcsPredicate.CODEC.fieldOf("condition")
                                .forGetter(ConditionalBoolPredicate::getCondition),
                        EcsPredicate.CODEC.fieldOf("then")
                                .forGetter(ConditionalBoolPredicate::getThenPredicate),
                        EcsPredicate.CODEC.fieldOf("else")
                                .forGetter(ConditionalBoolPredicate::getElsePredicate))
                .apply(instance, ConditionalBoolPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("conditional_bool");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        if (!(condition instanceof BoolPredicate condBool)) {
            return false;
        }
        EcsPredicate branch = Boolean.TRUE.equals(condBool.check(source, self)) ? thenPredicate : elsePredicate;
        return branch instanceof BoolPredicate branchBool && Boolean.TRUE.equals(branchBool.check(source, self));
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>(condition.recheckOn());
        events.addAll(thenPredicate.recheckOn());
        events.addAll(elsePredicate.recheckOn());
        return events;
    }
}
