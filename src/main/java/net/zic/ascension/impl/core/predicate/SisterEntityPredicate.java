package net.zic.ascension.impl.core.predicate;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.neoforged.bus.api.Event;
import net.zic.ascension.impl.core.event.AddedEvent;
import net.zic.ascension.AscensionCraft;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Collection;
import java.util.Set;

@RegisterEcsPredicate
public class SisterEntityPredicate implements EcsPredicate {
    private final Identifier toCheck;

    public SisterEntityPredicate(Identifier toCheck) {
        this.toCheck = toCheck;
    }

    public MapCodec<? extends EcsPredicate> codec() {
        return getCodec();
    }

    public Identifier getSister() {
        return toCheck;
    }

    public static MapCodec<SisterEntityPredicate> getCodec() {
        return RecordCodecBuilder
                .<SisterEntityPredicate>mapCodec(instance -> instance
                        .group(Identifier.CODEC.fieldOf("sister").forGetter(SisterEntityPredicate::getSister))
                        .apply(instance, SisterEntityPredicate::new));
    }

    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("predicate/sister_entity");
    }

    public Boolean check(OriginSource source, EcsEntityInstance self) {
        return AscensionOriginSourceHelper.hasEcsEntity(source, toCheck);
    }

    public Collection<Class<? extends Event>> recheckOn() {
        return Set.of(AddedEvent.class);
    }
}
