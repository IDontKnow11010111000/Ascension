package net.zic.ascension.impl.core.predicate;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.neoforged.bus.api.Event;
import net.zic.ascension.api.ascension.event.ecs_entity.EcsEntityEvent;

import net.zic.ascension.AscensionCraft;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;
import java.util.Collection;
import java.util.Set;

@RegisterEcsPredicate
public class SisterEntityPredicate implements EcsPredicate {
    private final Identifier toCheck;
    private final Optional<Identifier> componentId;

    public SisterEntityPredicate(Identifier toCheck, Optional<Identifier> componentId) {
        this.toCheck = toCheck;
        this.componentId = componentId;
    }

    public MapCodec<? extends EcsPredicate> codec() {
        return getCodec();
    }

    public Identifier getSister() {
        return toCheck;
    }

    public Optional<Identifier> getComponentId() {
        return componentId;
    }

    public static MapCodec<SisterEntityPredicate> getCodec() {
        return RecordCodecBuilder
                .<SisterEntityPredicate>mapCodec(instance -> instance
                        .group(Identifier.CODEC.fieldOf("sister").forGetter(SisterEntityPredicate::getSister),
                                Identifier.CODEC.optionalFieldOf("component_id")
                                        .forGetter(SisterEntityPredicate::getComponentId))
                        .apply(instance, SisterEntityPredicate::new));
    }

    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("sister_entity_predicate");
    }

    public Boolean check(OriginSource source, EcsEntityInstance self) {
        if (AscensionOriginSourceHelper.hasEcsEntity(source, toCheck)) {
            if (componentId.isPresent()) {
                var instance = AscensionOriginSourceHelper.getEcsEntity(source, toCheck);
                return instance != null && instance.getComponentHolder().hasComponent(componentId.get());
            }
            return true;
        }
        return false;
    }

    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return Set.of(EcsEntityEvent.Added.class, EcsEntityEvent.Removed.class);
    }
}
