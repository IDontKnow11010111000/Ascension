package net.zic.ascension.impl.core.system;

import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityDataSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.AddEcsEntitiesComponent;
import net.zic.ascension.impl.core.component.MultiEvolutionComponent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class EcsEntityEvolutionSystem implements PredicateSystem {
    private static final int MAX_CHAIN_DEPTH = 16;

    @Override
    public void check(OriginSource source, EcsEntityInstance instance) {
        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null || !holder.hasEcsEntity(instance.getEcsEntityId())) {
            return;
        }

        // 1. Evaluate any newly satisfied AddEcsEntitiesComponent entries
        if (instance.getComponentHolder().hasComponent(AddEcsEntitiesComponent.getIdentifier())) {
            EcsEntityDataSource.evaluateAddsFixedPoint(source, holder, true);
        }

        // 2. Attempt evolution (and chain if the evolved entity immediately meets
        // another evolution)
        Set<Identifier> visitedTargets = new HashSet<>();
        visitedTargets.add(instance.getEcsEntityId());
        for (EcsEntityHolder.EvolutionRecord record : holder.getEvolutionHistory()) {
            visitedTargets.addAll(record.consumedIds());
        }
        EcsEntityInstance current = instance;
        int depth = 0;

        while (current != null
                && depth < MAX_CHAIN_DEPTH
                && holder.hasEcsEntity(current.getEcsEntityId())) {

            Identifier currentId = current.getEcsEntityId();
            EcsComponentInstance<?> evoCompInstance = current.getComponentHolder()
                    .getComponent(MultiEvolutionComponent.getIdentifier());
            if (evoCompInstance == null || !(evoCompInstance.getComponent() instanceof MultiEvolutionComponent evo)) {
                AscensionCraft.LOGGER.info("[EVO DEBUG] {} has no MultiEvolutionComponent (depth={})", currentId,
                        depth);
                break;
            }

            Identifier targetId = evo.getTargetEntity();
            if (!evo.canEvolve(source, holder, current)) {
                AscensionCraft.LOGGER.info(
                        "[EVO DEBUG] {} cannot evolve -> target={}, required={}, held={}, hasTarget={}",
                        currentId,
                        targetId,
                        evo.getRequiredEntities(),
                        holder.getEcsEntityIds(),
                        holder.hasEcsEntity(targetId));
                break;
            }

            if (!visitedTargets.add(targetId)) {
                AscensionCraft.LOGGER.info("[EVO DEBUG] {} cycle halted -> target {} already visited ({})",
                        currentId, targetId, visitedTargets);
                break; // Cycle detected (e.g., A -> B -> A)
            }

            EcsEntityInstance replacement = EcsEntityInstance.create(targetId, source.getRegistryAccess());
            if (replacement == null) {
                AscensionCraft.LOGGER.warn("[EVO DEBUG] {} failed to create target instance {} (returned null)",
                        currentId, targetId);
                break;
            }

            Set<Identifier> consumedIds = evo.getConsumedEntities(current);
            List<EcsEntityInstance> consumedInstances = new ArrayList<>(consumedIds.size());
            for (Identifier consumedId : consumedIds) {
                EcsEntityInstance prev = holder.getEcsEntity(consumedId);
                if (prev != null) {
                    consumedInstances.add(prev);
                    holder.archiveForUnwind(prev);
                }
            }

            for (EcsEntityInstance prev : consumedInstances) {
                prev.onRemoved(source);
            }

            if (!holder.replaceEcsEntities(consumedIds, replacement)) {
                AscensionCraft.LOGGER.warn("[EVO DEBUG] {} replaceEcsEntities failed for consumed={} -> target={}",
                        currentId, consumedIds, targetId);
                break;
            }

            holder.recordEvolutionHistory(new EcsEntityHolder.EvolutionRecord(consumedIds, targetId));
            replacement.onAdded(source);

            // Evaluate any AddEcsEntitiesComponent unlocked by the new evolution
            EcsEntityDataSource.evaluateAddsFixedPoint(source, holder, true);

            current = replacement;
            depth++;
        }
    }
}
