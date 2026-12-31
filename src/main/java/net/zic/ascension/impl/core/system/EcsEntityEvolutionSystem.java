package net.zic.ascension.impl.core.system;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityDataSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.zic.ascension.api.ascension.core.system.OnAddedSystem;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.MultiEvolutionComponent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class EcsEntityEvolutionSystem implements PredicateSystem, OnAddedSystem {
    public static final EcsEntityEvolutionSystem INSTANCE = new EcsEntityEvolutionSystem();

    private static final int MAX_CHAIN_DEPTH = 16;

    @Override
    public void onAdded(OriginSource source, EcsEntityInstance instance) {
        check(source, instance);
    }

    @Override
    public void onRemoved(OriginSource source, EcsEntityInstance instance) {
    }

    @Override
    public void check(OriginSource source, EcsEntityInstance instance) {
        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null) {
            return;
        }

        // If this instance is currently suspended, let RequirementSystem check if it
        // can wake up
        if (holder.isSuspended(instance.getEcsEntityId())) {
            RequirementSystem.INSTANCE.check(source, instance);
            return;
        }

        if (!holder.hasEcsEntity(instance.getEcsEntityId())) {
            return;
        }

        // 0. Auto-devolve if an ancestor evolution condition or RequirementComponent
        // failed
        if (!holder.getEvolutionHistory().isEmpty()
                && holder.shouldAutoDevolve(source, instance.getEcsEntityId())) {
            Identifier targetToDevolve = instance.getEcsEntityId();
            for (int d = 0; d < MAX_CHAIN_DEPTH && holder.shouldAutoDevolve(source, targetToDevolve); d++) {
                if (!AscensionOriginSourceHelper.devolveEcsEntity(source, targetToDevolve)) {
                    break;
                }
                targetToDevolve = List.copyOf(holder.getEcsEntities()).stream()
                        .map(EcsEntityInstance::getEcsEntityId)
                        .filter(id -> holder.shouldAutoDevolve(source, id))
                        .findFirst()
                        .orElse(null);
                if (targetToDevolve == null) {
                    break;
                }
            }
            EcsEntityDataSource.evaluateAddsFixedPoint(source, holder, true);
            source.markDataSourceDirty(CoreDataSources.ECS_ENTITY_DATA_SOURCE.getId());
            return;
        }

        // 1. Expand/revoke AddEcsEntitiesComponent entries
        if (instance.getEcsEntity().hasAddEntities()) {
            int beforeCount = holder.getEcsEntities().size();
            source.startProcess("add_ecs_entity_children");
            try {
                EcsEntityDataSource.evaluateAddsFixedPoint(source, holder, true);
                if (holder.getEcsEntities().size() != beforeCount) {
                    source.markDataSourceDirty(CoreDataSources.ECS_ENTITY_DATA_SOURCE.getId());
                }
            } finally {
                AscensionOriginSourceHelper.resolveProcess(source, "add_ecs_entity_children");
            }
        }

        // 2. Chain automatic evolutions
        if (!instance.getEcsEntity().hasAutoEvolution()) {
            return;
        }

        Set<Identifier> visitedTargets = new HashSet<>();
        visitedTargets.add(instance.getEcsEntityId());
        holder.getEvolutionHistory().forEach(r -> visitedTargets.add(r.targetId()));

        EcsEntityInstance current = instance;
        for (int depth = 0; depth < MAX_CHAIN_DEPTH && current != null; depth++) {
            if (!current.getEcsEntity().hasAutoEvolution() || !holder.hasEcsEntity(current.getEcsEntityId())) {
                break;
            }
            EcsComponentInstance<?> comp = current.getComponentHolder()
                    .getComponent(MultiEvolutionComponent.getIdentifier());
            if (comp == null || !(comp.getComponent() instanceof MultiEvolutionComponent evo)
                    || evo.isManual() || !evo.canEvolve(source, holder, current)) {
                break;
            }
            Identifier targetId = evo.getTargetEntity();
            if (!visitedTargets.add(targetId)
                    || !AscensionOriginSourceHelper.executeEvolution(source, holder, current, evo, false)) {
                break;
            }
            current = holder.getEcsEntity(targetId);
        }
    }
}
