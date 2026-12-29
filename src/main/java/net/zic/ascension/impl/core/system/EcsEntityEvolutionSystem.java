package net.zic.ascension.impl.core.system;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityDataSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.AddEcsEntitiesComponent;
import net.zic.ascension.impl.core.component.MultiEvolutionComponent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class EcsEntityEvolutionSystem implements PredicateSystem {
    private static final int MAX_CHAIN_DEPTH = 16;

    @Override
    public void check(OriginSource source, EcsEntityInstance instance) {
        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null || !holder.hasEcsEntity(instance.getEcsEntityId())) {
            return;
        }

        // 0. Revert any automatic evolution whose ancestor predicate condition is no
        // longer met
        if (holder.shouldAutoDevolve(source, instance.getEcsEntityId())) {
            Identifier targetToDevolve = instance.getEcsEntityId();
            int devolveDepth = 0;
            while (devolveDepth != MAX_CHAIN_DEPTH && holder.shouldAutoDevolve(source, targetToDevolve)) {
                if (!AscensionOriginSourceHelper.devolveEcsEntity(source, targetToDevolve)) {
                    break;
                }
                EcsEntityInstance nextFailed = null;
                for (EcsEntityInstance active : List.copyOf(holder.getEcsEntities())) {
                    if (holder.shouldAutoDevolve(source, active.getEcsEntityId())) {
                        nextFailed = active;
                        break;
                    }
                }
                if (nextFailed == null) {
                    break;
                }
                targetToDevolve = nextFailed.getEcsEntityId();
                devolveDepth++;
            }
            return;
        }

        // 1. Evaluate any newly satisfied AddEcsEntitiesComponent entries
        if (instance.getComponentHolder().hasComponent(AddEcsEntitiesComponent.getIdentifier())) {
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

        // 2. Attempt evolution (and chain if the evolved entity immediately meets
        // another evolution)
        Set<Identifier> visitedTargets = new HashSet<>();
        visitedTargets.add(instance.getEcsEntityId());
        for (EcsEntityHolder.EvolutionRecord record : holder.getEvolutionHistory()) {
            visitedTargets.add(record.targetId());
        }

        EcsEntityInstance current = instance;
        int depth = 0;

        while (current != null
                && depth != MAX_CHAIN_DEPTH
                && holder.hasEcsEntity(current.getEcsEntityId())) {

            EcsComponentInstance<?> evoCompInstance = current.getComponentHolder()
                    .getComponent(MultiEvolutionComponent.getIdentifier());
            if (evoCompInstance == null || !(evoCompInstance.getComponent() instanceof MultiEvolutionComponent evo)) {
                break;
            }
            if (evo.isManual() || !evo.canEvolve(source, holder, current)) {
                break;
            }

            Identifier targetId = evo.getTargetEntity();
            if (!visitedTargets.add(targetId)) {
                break;
            }

            EcsEntityInstance replacement = EcsEntityInstance.create(targetId, source.getRegistryAccess());
            if (replacement == null) {
                break;
            }

            Set<Identifier> consumedIds = evo.getConsumedEntities(current);
            List<Map.Entry<EcsEntityInstance, Boolean>> consumedEntries = new ArrayList<>(consumedIds.size());
            for (Identifier consumedId : consumedIds) {
                EcsEntityInstance prev = holder.getEcsEntity(consumedId);
                if (prev != null) {
                    consumedEntries.add(Map.entry(prev, EcsEntityDataSource.isInitialized(holder, consumedId)));
                }
            }

            source.startProcess("auto_evolve_ecs_entity");
            try {
                if (!holder.replaceEcsEntities(consumedIds, replacement)) {
                    break;
                }

                for (Map.Entry<EcsEntityInstance, Boolean> entry : consumedEntries) {
                    if (entry.getValue()) {
                        entry.getKey().onRemoved(source);
                    }
                    AscensionOriginSourceHelper.broadcastEcsEntityRemoved(source, entry.getKey());
                }

                holder.recordEvolutionHistory(new EcsEntityHolder.EvolutionRecord(consumedIds, targetId));
                EcsEntityDataSource.markInitialized(holder, targetId);
                replacement.onAdded(source);
                AscensionOriginSourceHelper.broadcastEcsEntityAdded(source, replacement);

                EcsEntityDataSource.evaluateAddsFixedPoint(source, holder, true);
                source.markDataSourceDirty(CoreDataSources.ECS_ENTITY_DATA_SOURCE.getId());
            } finally {
                AscensionOriginSourceHelper.resolveProcess(source, "auto_evolve_ecs_entity");
            }

            current = replacement;
            depth++;
        }
    }
}
