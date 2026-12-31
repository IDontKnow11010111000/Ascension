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
import java.util.List;
import java.util.Set;

@RegisterEcsPredicate
public class AnyOfPredicate implements BoolPredicate {
    private final List<BoolOperand> operands;

    public AnyOfPredicate(List<BoolOperand> operands) {
        for (BoolOperand operand : operands) {
            operand.validate("predicates");
        }
        this.operands = List.copyOf(operands);
    }

    public static AnyOfPredicate ofPredicates(List<EcsPredicate> predicates) {
        return new AnyOfPredicate(predicates.stream().map(BoolOperand::ofPredicate).toList());
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public List<BoolOperand> getOperands() {
        return operands;
    }

    public static MapCodec<AnyOfPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(BoolOperand.CODEC.listOf().fieldOf("predicates")
                        .forGetter(AnyOfPredicate::getOperands))
                .apply(instance, AnyOfPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("any_of");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        for (BoolOperand operand : operands) {
            if (operand.evaluate(source, self)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>();
        for (BoolOperand operand : operands) {
            operand.collectRecheckEvents(events);
        }
        return events;
    }
}
