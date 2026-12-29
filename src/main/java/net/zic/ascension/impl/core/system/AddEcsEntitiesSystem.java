package net.zic.ascension.impl.core.system;

import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityDataSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.AddEcsEntitiesComponent;

public final class AddEcsEntitiesSystem implements PredicateSystem {

    @Override
    public void check(OriginSource source, EcsEntityInstance instance) {
        if (!instance.getComponentHolder().hasComponent(AddEcsEntitiesComponent.getIdentifier())) {
            return;
        }

        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null || !holder.hasEcsEntity(instance.getEcsEntityId())) {
            return;
        }

        EcsEntityDataSource.evaluateAddsFixedPoint(source, holder, true);
    }
}
