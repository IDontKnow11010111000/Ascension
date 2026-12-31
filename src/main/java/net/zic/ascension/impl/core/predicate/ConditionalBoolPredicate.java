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

@RegisterEcsPredicate
public class ConditionalBoolPredicate implements BoolPredicate {

    private final BoolOperand condition;
    private final BoolOperand thenOperand;
    private final BoolOperand elseOperand;

    public ConditionalBoolPredicate(BoolOperand condition, BoolOperand thenOperand, BoolOperand elseOperand) {
        condition.validate("condition");
        thenOperand.validate("then");
        elseOperand.validate("else");
        this.condition = condition;
        this.thenOperand = thenOperand;
        this.elseOperand = elseOperand;
    }

    public ConditionalBoolPredicate(EcsPredicate condition, EcsPredicate thenPredicate, EcsPredicate elsePredicate) {
        this(
                BoolOperand.ofPredicate(condition),
                BoolOperand.ofPredicate(thenPredicate),
                BoolOperand.ofPredicate(elsePredicate));
    }

    public BoolOperand getCondition() {
        return condition;
    }

    public BoolOperand getThenOperand() {
        return thenOperand;
    }

    public BoolOperand getElseOperand() {
        return elseOperand;
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<ConditionalBoolPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        BoolOperand.CODEC.fieldOf("condition")
                                .forGetter(ConditionalBoolPredicate::getCondition),
                        BoolOperand.CODEC.fieldOf("then")
                                .forGetter(ConditionalBoolPredicate::getThenOperand),
                        BoolOperand.CODEC.fieldOf("else")
                                .forGetter(ConditionalBoolPredicate::getElseOperand))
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
        if (condition.value().right().isPresent()
                && !(condition.value().right().get() instanceof BoolPredicate)) {
            return false;
        }
        return condition.evaluate(source, self)
                ? thenOperand.evaluate(source, self)
                : elseOperand.evaluate(source, self);
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>();
        condition.collectRecheckEvents(events);
        thenOperand.collectRecheckEvents(events);
        elseOperand.collectRecheckEvents(events);
        return events;
    }
}
