package net.zic.ascension.impl.core.predicate;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.ascension.core.predicate.NumberPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.impl.core.predicate.Operand;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Evaluates {@code condition}: if true, returns {@code then}; otherwise returns
 * {@code else}.
 * Both {@code then} and {@code else} accept either a literal JSON number or a
 * {@link NumberPredicate}.
 */
@RegisterEcsPredicate
public class ConditionalNumberPredicate implements NumberPredicate {

    private final EcsPredicate condition;
    private final Operand thenOperand;
    private final Operand elseOperand;

    public ConditionalNumberPredicate(EcsPredicate condition, Operand thenOperand, Operand elseOperand) {
        if (!(condition instanceof BoolPredicate)) {
            AscensionCraft.LOGGER.error(
                    "ConditionalNumberPredicate 'condition' should be a BoolPredicate, but received: {} (will always take 'else')",
                    condition.identifier());
        }
        thenOperand.validate("then");
        elseOperand.validate("else");
        this.condition = condition;
        this.thenOperand = thenOperand;
        this.elseOperand = elseOperand;
    }

    public EcsPredicate getCondition() {
        return condition;
    }

    public Operand getThenOperand() {
        return thenOperand;
    }

    public Operand getElseOperand() {
        return elseOperand;
    }

    @Override
    public MapCodec<? extends NumberPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<ConditionalNumberPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        EcsPredicate.CODEC.fieldOf("condition")
                                .forGetter(ConditionalNumberPredicate::getCondition),
                        Operand.CODEC.fieldOf("then")
                                .forGetter(ConditionalNumberPredicate::getThenOperand),
                        Operand.CODEC.fieldOf("else")
                                .forGetter(ConditionalNumberPredicate::getElseOperand))
                .apply(instance, ConditionalNumberPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("conditional_number");
    }

    @Override
    public Number check(OriginSource source, EcsEntityInstance self) {
        boolean passed = condition instanceof BoolPredicate condBool
                && Boolean.TRUE.equals(condBool.check(source, self));
        return passed
                ? thenOperand.evaluate(source, self)
                : elseOperand.evaluate(source, self);
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>(condition.recheckOn());
        thenOperand.collectRecheckEvents(events);
        elseOperand.collectRecheckEvents(events);
        return events;
    }
}
