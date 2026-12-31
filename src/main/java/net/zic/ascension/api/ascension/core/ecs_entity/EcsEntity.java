package net.zic.ascension.api.ascension.core.ecs_entity;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import net.zic.ascension.impl.core.component.AddEcsEntitiesComponent;
import net.zic.ascension.impl.core.component.MultiEvolutionComponent;

import java.util.List;
import java.util.Optional;

public class EcsEntity {
    private final Optional<List<Identifier>> extendsEntities;
    private final List<EcsComponent<?>> components;
    private final boolean hasAddEntities;
    private final boolean hasAutoEvolution;

    public EcsEntity(Optional<List<Identifier>> extendsEntities, List<EcsComponent<?>> components) {
        this.extendsEntities = extendsEntities;
        this.components = components;

        boolean addFlag = false;
        boolean autoEvoFlag = false;
        for (EcsComponent<?> component : components) {
            if (component instanceof AddEcsEntitiesComponent) {
                addFlag = true;
            } else if (component instanceof MultiEvolutionComponent evo && !evo.isManual()) {
                autoEvoFlag = true;
            }
        }
        this.hasAddEntities = addFlag;
        this.hasAutoEvolution = autoEvoFlag;
    }

    public Optional<List<Identifier>> getExtends() {
        return extendsEntities;
    }

    public List<EcsComponent<?>> getComponents() {
        return components;
    }

    public boolean hasAddEntities() {
        return hasAddEntities;
    }

    public boolean hasAutoEvolution() {
        return hasAutoEvolution;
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
