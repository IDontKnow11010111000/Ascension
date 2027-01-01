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
public class OneOfPredicate implements BoolPredicate {
    private final List<BoolOperand> operands;

    public OneOfPredicate(List<BoolOperand> operands) {
        for (BoolOperand operand : operands) {
            operand.validate("predicates");
        }
        this.operands = List.copyOf(operands);
    }

    public static OneOfPredicate ofPredicates(List<EcsPredicate> predicates) {
        return new OneOfPredicate(predicates.stream().map(BoolOperand::ofPredicate).toList());
    }

    public List<BoolOperand> getOperands() {
        return operands;
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<OneOfPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(BoolOperand.CODEC.listOf().fieldOf("predicates")
                        .forGetter(OneOfPredicate::getOperands))
                .apply(instance, OneOfPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("one_of");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        int trueCount = 0;
        for (BoolOperand operand : operands) {
            if (operand.evaluate(source, self)) {
                trueCount++;
                if (trueCount > 1) {
                    return false;
                }
            }
        }
        return trueCount == 1;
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
