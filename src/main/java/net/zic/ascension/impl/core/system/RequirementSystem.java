package net.zic.ascension.impl.core.system;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.ascension.core.system.OnAddedSystem;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.RequirementComponent;

public final class RequirementSystem implements PredicateSystem, OnAddedSystem {
    public static final RequirementSystem INSTANCE = new RequirementSystem();

    @Override
    public void onAdded(OriginSource source, EcsEntityInstance instance) {
        check(source, instance);
    }

    @Override
    public void onRemoved(OriginSource source, EcsEntityInstance instance) {
    }

    @Override
    public void check(OriginSource source, EcsEntityInstance instance) {
        if (source == null || instance == null) {
            return;
        }

        EcsComponentInstance<?> comp = instance.getComponentHolder()
                .getComponent(RequirementComponent.getIdentifier());
        if (comp == null || !(comp.getComponent() instanceof RequirementComponent req)) {
            return;
        }

        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null) {
            return;
        }

        Identifier id = instance.getEcsEntityId();
        boolean met = req.isMet(source, instance);

        if (holder.hasEcsEntity(id)) {
            if (!met) {
                AscensionOriginSourceHelper.suspendEcsEntity(source, id);
            }
        } else if (holder.isSuspended(id)) {
            if (met) {
                AscensionOriginSourceHelper.unsuspendEcsEntity(source, id);
            }
        }
    }
}
