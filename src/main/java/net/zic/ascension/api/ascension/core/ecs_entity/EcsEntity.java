package net.zic.ascension.api.ascension.core.ecs_entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.api.ascension.core.RegisterEcsEntity;

import java.util.List;
import java.util.Optional;

/**
 * A ecsEntity as defined in the ecsEntity registry.
 * Holds the configuration and the logic, per-origin state belongs in
 * {@link EcsEntityData}.
 * EcsEntitys held by an origin are always accessed through a
 * {@link EcsEntityInstance}, which pairs the ecsEntity with its typed data.
 * 
 * @param the data this ecsEntity creates and runs on
 */
@RegisterEcsEntity
public class EcsEntity implements EcsEntityType {
    private final List<EcsComponent<?>> components;

    public EcsEntity(List<EcsComponent<?>> components) {
        this.components = components;
    }

    public void bootstrap() {
        EcsEntityType.registerType(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "ecs_entity"),
                this.codec());
    }

    @Override
    public MapCodec<EcsEntity> codec() {
        return RecordCodecBuilder.<EcsEntity>mapCodec(instance -> instance.group(
                Codec.list(EcsComponent.CODEC).fieldOf("components")
                        .forGetter(EcsEntity::getComponents))
                .apply(instance, EcsEntity::new));
    }

    public List<EcsComponent<?>> getComponents() {
        return components;
    }

    @SuppressWarnings("unchecked")
    public <E extends EcsComponentData, T extends EcsComponent<E>> Optional<T> getComponent(Class<T> componentClass) {
        for (EcsComponent<?> rawComponent : getComponents()) {
            if (componentClass.isInstance(rawComponent)) {
                return Optional.of((T) rawComponent);
            }
        }

        return Optional.empty();
    }

    /**
     * called when the ecsEntity is added to an origin source
     * 
     * @param source   the origin source it is being added to
     * @param instance the instance being added
     */
    public void onAdded(OriginSource source, EcsEntityInstance instance) {
    }

    /**
     * Called when the ecsEntity is removed from a source
     * 
     * @param source   the source it is removed from
     * @param instance the instance being removed
     */
    public void onRemoved(OriginSource source, EcsEntityInstance instance) {
    };

    // called when an entity that owns an origin detects the ecsEntity was added
    public void applyToEntity(LivingEntity entity, EcsEntityInstance instance) {
    }

    // called when either an entity is detached from an origin or the ecsEntity is
    // removed from the origin
    public void removeFromEntity(LivingEntity entity, EcsEntityInstance instance) {
    }
}
