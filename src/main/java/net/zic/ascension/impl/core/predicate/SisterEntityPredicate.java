package net.zic.ascension.impl.core.predicate;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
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
public class SisterEntityPredicate implements BoolPredicate {
    private final Identifier toCheck;
    private final Optional<Identifier> componentId;

    public SisterEntityPredicate(Identifier toCheck, Optional<Identifier> componentId) {
        this.toCheck = toCheck;
        this.componentId = componentId;
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return CODEC;
    }

    public Identifier getSister() {
        return toCheck;
    }

    public Optional<Identifier> getComponentId() {
        return componentId;
    }

    public static final MapCodec<SisterEntityPredicate> CODEC = RecordCodecBuilder
            .mapCodec(instance -> instance
                    .group(Identifier.CODEC.fieldOf("sister").forGetter(SisterEntityPredicate::getSister),
                            Identifier.CODEC.optionalFieldOf("component_id")
                                    .forGetter(SisterEntityPredicate::getComponentId))
                    .apply(instance, SisterEntityPredicate::new));

    public static MapCodec<SisterEntityPredicate> getCodec() {
        return CODEC;
    }

    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("sister_entity");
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
