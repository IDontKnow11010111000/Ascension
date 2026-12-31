package net.zic.ascension.impl.core.predicate;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * An operand that is either a literal {@code boolean} or a
 * {@link BoolPredicate}.
 */
public record BoolOperand(Either<Boolean, EcsPredicate> value) {
    public static final Codec<BoolOperand> CODEC = Codec.either(Codec.BOOL, EcsPredicate.CODEC)
            .xmap(BoolOperand::new, BoolOperand::value);

    public static BoolOperand ofConstant(boolean constant) {
        return new BoolOperand(Either.left(constant));
    }

    public static BoolOperand ofPredicate(EcsPredicate predicate) {
        return new BoolOperand(Either.right(predicate));
    }

    public boolean evaluate(OriginSource source, EcsEntityInstance self) {
        return value.map(
                literal -> literal,
                pred -> pred instanceof BoolPredicate boolPredicate
                        && Boolean.TRUE.equals(boolPredicate.check(source, self)));
    }

    public void collectRecheckEvents(Set<Class<? extends OriginSourceEvent>> out) {
        value.ifRight(pred -> out.addAll(pred.recheckOn()));
    }

    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        var out = new HashSet<Class<? extends OriginSourceEvent>>();
        collectRecheckEvents(out);
        return out;
    }

    public void validate(String fieldName) {
        value.ifRight(pred -> {
            if (!(pred instanceof BoolPredicate)) {
                AscensionCraft.LOGGER.error(
                        "BoolOperand '{}' should be a BoolPredicate or boolean, but received: {}",
                        fieldName,
                        pred.identifier());
            }
        });
    }
}
