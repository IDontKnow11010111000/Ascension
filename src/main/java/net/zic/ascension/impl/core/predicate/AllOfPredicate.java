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
public class AllOfPredicate implements BoolPredicate {
    private final List<EcsPredicate> predicates;

    public AllOfPredicate(List<EcsPredicate> predicates) {
        for (EcsPredicate predicate : predicates) {
            if (!(predicate instanceof BoolPredicate)) {
                AscensionCraft.LOGGER
                        .error("Predicate should be a BoolPredicate, but is a different predicate type: "
                                + predicate.identifier()
                                + "\nThis predicate (" + identifier() + ") will always evaluate to false.");
            }
        }
        this.predicates = List.copyOf(predicates);
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public List<EcsPredicate> getPredicates() {
        return predicates;
    }

    public static MapCodec<AllOfPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(EcsPredicate.CODEC.listOf().fieldOf("predicates")
                        .forGetter(AllOfPredicate::getPredicates))
                .apply(instance, AllOfPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("all_of");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        for (EcsPredicate predicate : predicates) {
            if (!(predicate instanceof BoolPredicate boolPredicate)
                    || !Boolean.TRUE.equals(boolPredicate.check(source, self))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>();
        for (EcsPredicate predicate : predicates) {
            events.addAll(predicate.recheckOn());
        }
        return events;
    }
}
