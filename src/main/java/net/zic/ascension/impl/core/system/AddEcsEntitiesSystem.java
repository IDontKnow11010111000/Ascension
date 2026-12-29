package net.zic.ascension.impl.core.system;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityDataSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.AddEcsEntitiesComponent;

import java.util.HashSet;
import java.util.Set;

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

        Set<Identifier> beforeIds = new HashSet<>(holder.getEcsEntityIds());
        source.startProcess("add_ecs_entity_children");
        try {
            EcsEntityDataSource.evaluateAddsFixedPoint(source, holder, true);
            if (!beforeIds.equals(holder.getEcsEntityIds())) {
                source.markDataSourceDirty(CoreDataSources.ECS_ENTITY_DATA_SOURCE.getId());
            }
        } finally {
            AscensionOriginSourceHelper.resolveProcess(source, "add_ecs_entity_children");
        }
    }
}
