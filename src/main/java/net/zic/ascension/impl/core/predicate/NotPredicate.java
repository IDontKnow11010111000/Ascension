package net.zic.ascension.impl.core.predicate;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.ascension.core.predicate.NumberPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.AscensionCraft;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Collection;

@RegisterEcsPredicate
public class NotPredicate implements BoolPredicate {
    private final EcsPredicate predicate;

    public NotPredicate(EcsPredicate predicate) {
        if (!(predicate instanceof BoolPredicate)) {
            AscensionCraft.LOGGER
                    .error("Predicate should be a BoolPredicate, but is a different predicate type: "
                            + predicate.identifier()
                            + "\nThis predicate (" + identifier() + ") will always evaluate to false.");
        }
        this.predicate = predicate;
    }

    public static boolean approxEquals(double a, double b) {
        double diff = Math.abs(a - b);
        return diff <= 1e-12 || diff <= 1e-10 * Math.max(Math.abs(a), Math.abs(b));
    }

    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public EcsPredicate getPredicate() {
        return (EcsPredicate) predicate;
    }

    public static MapCodec<NotPredicate> getCodec() {
        return RecordCodecBuilder
                .<NotPredicate>mapCodec(instance -> instance
                        .group(EcsPredicate.CODEC.fieldOf("predicate")
                                .forGetter(NotPredicate::getPredicate))
                        .apply(instance, NotPredicate::new));
    }

    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("not");
    }

    public Boolean check(OriginSource source, EcsEntityInstance self) {
        if (!(predicate instanceof BoolPredicate)) {
            AscensionCraft.LOGGER
                    .error("Predicate should be a BoolPredicate, but is a different predicate type: "
                            + predicate.identifier()
                            + "\nThis predicate (" + identifier() + ") will always evaluate to false.");
            return false;
        } else {
            return !((BoolPredicate) predicate).check(source, self);
        }
    }

    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return predicate.recheckOn();
    }
}
