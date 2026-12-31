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

@RegisterEcsPredicate
public class NotPredicate implements BoolPredicate {
    private final BoolOperand operand;

    public NotPredicate(BoolOperand operand) {
        operand.validate("predicate");
        this.operand = operand;
    }

    public NotPredicate(EcsPredicate predicate) {
        this(BoolOperand.ofPredicate(predicate));
    }

    public static boolean approxEquals(double a, double b) {
        double diff = Math.abs(a - b);
        return diff <= 1e-12 || diff <= 1e-10 * Math.max(Math.abs(a), Math.abs(b));
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public BoolOperand getOperand() {
        return operand;
    }

    public static MapCodec<NotPredicate> getCodec() {
        return RecordCodecBuilder
                .<NotPredicate>mapCodec(instance -> instance
                        .group(BoolOperand.CODEC.fieldOf("predicate")
                                .forGetter(NotPredicate::getOperand))
                        .apply(instance, NotPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("not");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        if (operand.value().right().isPresent()
                && !(operand.value().right().get() instanceof BoolPredicate)) {
            return false;
        }
        return !operand.evaluate(source, self);
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return operand.recheckOn();
    }
}
