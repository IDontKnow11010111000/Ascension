package net.zic.ascension.impl.core.predicate;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.util.Collection;
import java.util.List;

@RegisterEcsPredicate
public class SelfHasComponentPredicate implements BoolPredicate {
    private final Identifier componentId;

    public SelfHasComponentPredicate(Identifier componentId) {
        this.componentId = componentId;
    }

    public Identifier getComponentId() {
        return componentId;
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<SelfHasComponentPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(Identifier.CODEC.fieldOf("component_id")
                        .forGetter(SelfHasComponentPredicate::getComponentId))
                .apply(instance, SelfHasComponentPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("self_has_component");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        return self != null && self.getComponentHolder().getComponent(componentId) != null;
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return List.of();
    }
}
