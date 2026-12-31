package net.zic.ascension.impl.core.predicate;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.NumberPredicate;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.util.Set;
import java.util.HashSet;
import java.util.Collection;

/**
 * An operand that is either a literal {@code double} or a
 * {@link NumberPredicate}.
 */
public record Operand(Either<Double, EcsPredicate> value) {
    public static final Codec<Operand> CODEC = Codec.either(Codec.DOUBLE, EcsPredicate.CODEC)
            .xmap(Operand::new, Operand::value);

    public static Operand ofConstant(double constant) {
        return new Operand(Either.left(constant));
    }

    public static Operand ofPredicate(EcsPredicate predicate) {
        return new Operand(Either.right(predicate));
    }

    public double evaluate(OriginSource source, EcsEntityInstance self) {
        return value.map(
                literal -> Double.isFinite(literal) ? literal : 0.0D,
                pred -> {
                    if (!(pred instanceof NumberPredicate countPredicate)) {
                        return 0.0D;
                    }
                    Number raw = countPredicate.check(source, self);
                    double resolved = raw == null ? 0.0D : raw.doubleValue();
                    return Double.isFinite(resolved) ? resolved : 0.0D;
                });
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
            if (!(pred instanceof NumberPredicate)) {
                AscensionCraft.LOGGER.error(
                        "FunctionCountPredicate '{}' should be a CountPredicate or number, but received: {}",
                        fieldName,
                        pred.identifier());
            }
        });
    }
}
