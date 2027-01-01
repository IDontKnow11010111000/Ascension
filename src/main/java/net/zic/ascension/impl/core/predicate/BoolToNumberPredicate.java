package net.zic.ascension.impl.core.predicate;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.ascension.core.predicate.NumberPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.util.Collection;

@RegisterEcsPredicate
public class BoolToNumberPredicate implements NumberPredicate {
    private final BoolOperand predicate;

    public BoolToNumberPredicate(BoolOperand predicate) {
        predicate.validate("predicate");
        this.predicate = predicate;
    }

    public BoolToNumberPredicate(EcsPredicate predicate) {
        this(BoolOperand.ofPredicate(predicate));
    }

    public BoolOperand getPredicate() {
        return predicate;
    }

    @Override
    public MapCodec<? extends NumberPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<BoolToNumberPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(BoolOperand.CODEC.fieldOf("predicate")
                        .forGetter(BoolToNumberPredicate::getPredicate))
                .apply(instance, BoolToNumberPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("bool_to_number");
    }

    @Override
    public Number check(OriginSource source, EcsEntityInstance self) {
        return predicate.evaluate(source, self) ? 1.0D : 0.0D;
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return predicate.recheckOn();
    }
}
