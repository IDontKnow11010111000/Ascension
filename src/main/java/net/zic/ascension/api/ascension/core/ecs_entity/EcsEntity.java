package net.zic.ascension.api.ascension.core.ecs_entity;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;

import java.util.List;
import java.util.Optional;

/**
 * A ecsEntity as defined in the ecsEntity registry.
 * Holds the configuration and the logic, per-origin state belongs in
 * {@link EcsEntityData}.
 * EcsEntities held by an origin are always accessed through a
 * {@link EcsEntityInstance}, which pairs the ecsEntity with its typed data.
 * 
 * @param the data this ecsEntity creates and runs on
 */
public class EcsEntity {
    private final Optional<List<Identifier>> extendsEntities;
    private List<EcsComponent<?>> components;

    public EcsEntity(Optional<List<Identifier>> extendsEntities, List<EcsComponent<?>> components) {
        this.extendsEntities = extendsEntities;
        this.components = components;
    }

    public Optional<List<Identifier>> getExtends() {
        return extendsEntities;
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
}
