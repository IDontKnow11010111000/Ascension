package net.zic.ascension.api.ascension.core.ecs_entity;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import net.zic.ascension.impl.core.component.AddEcsEntitiesComponent;
import net.zic.ascension.impl.core.component.MultiEvolutionComponent;

import java.util.List;
import java.util.Optional;
import java.util.Collection;
import java.util.Map;

public class EcsEntity {
    private final Optional<List<Identifier>> extendsEntities;
    private final Map<Identifier, EcsComponent<?>> components;
    private final boolean hasAddEntities;
    private final boolean hasAutoEvolution;

    public EcsEntity(Optional<List<Identifier>> extendsEntities, Map<Identifier, EcsComponent<?>> components) {
        this.extendsEntities = extendsEntities;
        this.components = components;

        boolean addFlag = false;
        boolean autoEvoFlag = false;
        for (EcsComponent<?> component : components.values()) {
            if (component instanceof AddEcsEntitiesComponent) {
                addFlag = true;
            } else if (component instanceof MultiEvolutionComponent evo && !evo.isManual()) {
                autoEvoFlag = true;
            }
        }
        this.hasAddEntities = addFlag;
        this.hasAutoEvolution = autoEvoFlag;
    }

    public Collection<EcsComponent<?>> getComponents() {
        return components.values();
    }

    public Optional<List<Identifier>> getExtends() {
        return extendsEntities;
    }

    public boolean hasAddEntities() {
        return hasAddEntities;
    }

    public boolean hasAutoEvolution() {
        return hasAutoEvolution;
    }

    @SuppressWarnings("unchecked")
    public <E extends EcsComponentData, T extends EcsComponent<E>> Optional<T> getComponent(Class<T> componentClass,
            Identifier id) {
        if (componentClass.isInstance(components.get(id))) {
            return Optional.of((T) components.get(id));
        }

        return Optional.empty();
    }
}
