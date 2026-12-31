package net.zic.ascension.api.ascension.core.ecs_entity;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.data_source.DataSource;
import net.zic.ascension.api.rpg_engine.source.data_source.LoadPriority;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;
import net.zic.ascension.impl.core.component.AddEcsEntitiesComponent;
import net.zic.ascension.impl.core.component.MultiEvolutionComponent;
import net.zic.ascension.impl.core.system.RequirementSystem;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public class EcsEntityDataSource implements DataSource<EcsEntityHolder> {
    public static final SerializerHandler<EcsEntityHolder> SERIALIZER_HANDLER = new EcsEntitySerializerHandler();
    public static final SyncHandler<EcsEntityHolder> FULL_PATCH_SYNC_HANDLER = new EcsEntitySyncHandlers.FullPatchSyncHandler();
    public static final SyncHandler<EcsEntityHolder> PARTIAL_PATCH_SYNC_HANDLER = new EcsEntitySyncHandlers.PartialPatchSyncHandler();

    // Tracks which entity IDs have already executed onAdded per holder so
    // DataSource.onAdded and DataSource.finishedLoading never double-fire or skip
    // entities regardless of which order OriginSource invokes them.
    private static final Map<EcsEntityHolder, Set<Identifier>> INITIALIZED_ENTITIES = Collections
            .synchronizedMap(new WeakHashMap<>());

    @Override
    public LoadPriority loadPriority() {
        return LoadPriority.HIGH;
    }

    @Override
    public void onAdded(OriginSource source, EcsEntityHolder holder) {
        triggerUnfiredOnAdded(source, holder);
    }

    @Override
    public void onRemoved(OriginSource source, EcsEntityHolder holder) {
        INITIALIZED_ENTITIES.remove(holder);
        for (EcsEntityInstance instance : List.copyOf(holder.loadedOrder.reversed())) {
            instance.onRemoved(source);
        }
    }

    @Override
    public void preFinishedLoading(OriginSource source, EcsEntityHolder holder) {
    }

    @Override
    public void finishedLoading(OriginSource source, EcsEntityHolder holder) {
        boolean alreadyAdded = INITIALIZED_ENTITIES.containsKey(holder);

        // 0. Suspend any root entities whose RequirementComponent is currently false
        for (EcsEntityInstance instance : List.copyOf(holder.loadedOrder)) {
            if (holder.hasEcsEntity(instance.getEcsEntityId())) {
                RequirementSystem.INSTANCE.check(source, instance);
            }
        }

        // 1. Expand all initial AddEcsEntitiesComponent chains on root entities
        evaluateAddsFixedPoint(source, holder, alreadyAdded);

        Runnable afterEachEvolution = () -> {
            if (alreadyAdded) {
                triggerUnfiredOnAdded(source, holder);
            }
            evaluateAddsFixedPoint(source, holder, alreadyAdded);
        };

        // 2. Replay saved evolutions (both manual and automatic) interleaved with
        // AddEcsEntitiesComponent fixed-point passes
        holder.replayPendingEvolutions(
                targetId -> EcsEntityInstance.create(targetId, source.getRegistryAccess()),
                (candidate, record) -> {
                    EcsComponentInstance<?> compInst = candidate.getComponentHolder()
                            .getComponent(MultiEvolutionComponent.getIdentifier());
                    if (compInst == null
                            || !(compInst.getComponent() instanceof MultiEvolutionComponent evo)
                            || !evo.getTargetEntity().equals(record.targetId())
                            || !evo.getConsumedEntities(candidate).equals(record.consumedIds())) {
                        return false;
                    }
                    return evo.isManual()
                            ? evo.hasStructuralRequirements(holder, candidate)
                            : evo.canEvolve(source, holder, candidate);
                },
                (consumed, wasInitialized) -> {
                    if (wasInitialized) {
                        consumed.onRemoved(source);
                    }
                },
                afterEachEvolution);

        // 3. Evaluate any newly added non-manual evolutions from datapack updates
        holder.evaluateAutomaticEvolutions(
                source,
                targetId -> EcsEntityInstance.create(targetId, source.getRegistryAccess()),
                (consumed, wasInitialized) -> {
                    if (wasInitialized) {
                        consumed.onRemoved(source);
                    }
                },
                afterEachEvolution);

        // 4. Catch any remaining unfired instances if OriginSource.onAdded already ran
        if (alreadyAdded) {
            triggerUnfiredOnAdded(source, holder);
        }

        holder.clearPendingChildSnapshots();
    }

    private static Set<Identifier> getFiredSet(EcsEntityHolder holder) {
        return INITIALIZED_ENTITIES.computeIfAbsent(holder, k -> new HashSet<>());
    }

    private static void triggerUnfiredOnAdded(OriginSource source, EcsEntityHolder holder) {
        Set<Identifier> fired = getFiredSet(holder);
        for (EcsEntityInstance instance : List.copyOf(holder.loadedOrder)) {
            Identifier id = instance.getEcsEntityId();
            if (holder.hasEcsEntity(id) && fired.add(id)) {
                instance.onAdded(source);
            }
        }
    }

    /**
     * Repeatedly evaluates AddEcsEntitiesComponent across active entities until
     * no further child EcsEntities can be added.
     *
     * @param triggerOnAdded true during live gameplay and post-onAdded
     *                       finishedLoading so newly added children run onAdded
     *                       immediately.
     */
    public static void evaluateAddsFixedPoint(OriginSource source, EcsEntityHolder holder, boolean triggerOnAdded) {
        if (!holder.hasAnyAddEntities()) {
            return;
        }
        Set<Identifier> fired = triggerOnAdded ? getFiredSet(holder) : Collections.emptySet();
        boolean changed;
        do {
            changed = false;
            if (!holder.hasAnyAddEntities()) {
                break;
            }
            for (EcsEntityInstance parent : List.copyOf(holder.loadedOrder)) {
                if (!parent.getEcsEntity().hasAddEntities() || !holder.hasEcsEntity(parent.getEcsEntityId())) {
                    continue;
                }
                EcsComponentInstance<?> compInstance = parent.getComponentHolder()
                        .getComponent(AddEcsEntitiesComponent.getIdentifier());

                if (compInstance != null
                        && compInstance.getComponent() instanceof AddEcsEntitiesComponent addComp
                        && compInstance.getData() instanceof AddEcsEntitiesComponent.Data addData) {

                    boolean parentMutated = false;

                    // 1. Revoke previously added children whose predicates no longer pass
                    for (Identifier existingChildId : List.copyOf(addData.getAddedChildren())) {
                        if (!addComp.canKeep(source, parent, existingChildId)) {
                            addData.removeAdded(existingChildId);
                            parentMutated = true;
                            if (holder.hasEcsEntity(existingChildId) || holder.hadEcsEntity(existingChildId)) {
                                revokeChildRecursive(source, holder, existingChildId);
                                changed = true;
                            }
                        }
                    }

                    // 2. Grant newly eligible children
                    for (Identifier childId : addComp.getEligibleEntities(source, parent)) {
                        if (!addData.hasAdded(childId) && !holder.hasEcsEntity(childId)) {
                            EcsEntityInstance child = EcsEntityInstance.create(childId, source.getRegistryAccess());
                            if (child != null) {
                                holder.applyPendingChildData(child);
                                if (holder.addEcsEntity(child)) {
                                    addData.recordAdded(childId);
                                    parentMutated = true;
                                    if (triggerOnAdded && fired.add(childId)) {
                                        child.onAdded(source);
                                        AscensionOriginSourceHelper.broadcastEcsEntityAdded(source, child);
                                    }
                                    changed = true;
                                }
                            }
                        }
                    }

                    if (parentMutated) {
                        parent.getComponentHolder().markComponentDirty(AddEcsEntitiesComponent.getIdentifier());
                        holder.markEcsEntityDirty(parent.getEcsEntityId());
                    }
                }
            }
        } while (changed);
    }

    private static void revokeChildRecursive(OriginSource source, EcsEntityHolder holder, Identifier childId) {
        holder.beginRevoking(childId);
        try {
            Identifier activeDescendant = holder.findActiveEvolvedDescendant(childId);
            while (activeDescendant != null) {
                if (!AscensionOriginSourceHelper.devolveEcsEntity(source, activeDescendant)) {
                    EcsEntityInstance descInst = holder.getEcsEntity(activeDescendant);
                    if (descInst != null) {
                        boolean wasInit = isInitialized(holder, activeDescendant);
                        if (holder.removeEcsEntityFinal(activeDescendant)) {
                            if (wasInit) {
                                descInst.onRemoved(source);
                            }
                            AscensionOriginSourceHelper.broadcastEcsEntityRemoved(source, descInst);
                        }
                    }
                    break;
                }
                activeDescendant = holder.findActiveEvolvedDescendant(childId);
            }

            EcsEntityInstance child = holder.getEcsEntity(childId);
            if (child == null) {
                return;
            }

            EcsComponentInstance<?> childAddComp = child.getComponentHolder()
                    .getComponent(AddEcsEntitiesComponent.getIdentifier());
            if (childAddComp != null && childAddComp.getData() instanceof AddEcsEntitiesComponent.Data childAddData) {
                for (Identifier grandChildId : List.copyOf(childAddData.getAddedChildren())) {
                    childAddData.removeAdded(grandChildId);
                    revokeChildRecursive(source, holder, grandChildId);
                }
            }

            boolean wasInitialized = isInitialized(holder, childId);
            if (holder.removeEcsEntityFinal(childId)) {
                if (wasInitialized) {
                    child.onRemoved(source);
                }
                AscensionOriginSourceHelper.broadcastEcsEntityRemoved(source, child);
            }
        } finally {
            holder.endRevoking(childId);
        }
    }

    static void clearHolderInitialized(EcsEntityHolder holder) {
        INITIALIZED_ENTITIES.remove(holder);
    }

    public static boolean isInitialized(EcsEntityHolder holder, Identifier id) {
        Set<Identifier> fired = INITIALIZED_ENTITIES.get(holder);
        return fired != null && fired.contains(id);
    }

    public static void markInitialized(EcsEntityHolder holder, Identifier id) {
        Set<Identifier> fired = INITIALIZED_ENTITIES.get(holder);
        if (fired != null) {
            fired.add(id);
        }
    }

    static boolean clearInitialized(EcsEntityHolder holder, Identifier id) {
        Set<Identifier> fired = INITIALIZED_ENTITIES.get(holder);
        return fired != null && fired.remove(id);
    }

    @Override
    public void applyToEntity(LivingEntity entity, EcsEntityHolder holder) {
        for (EcsEntityInstance instance : List.copyOf(holder.loadedOrder)) {
            instance.applyToEntity(entity);
        }
    }

    @Override
    public void removeFromEntity(LivingEntity entity, EcsEntityHolder holder) {
        for (EcsEntityInstance instance : List.copyOf(holder.loadedOrder).reversed()) {
            instance.removeFromEntity(entity);
        }
    }

    @Override
    public EcsEntityHolder newInstance(RegistryAccess access) {
        return new EcsEntityHolder();
    }

    @Override
    public Class<EcsEntityHolder> getInstanceClass() {
        return EcsEntityHolder.class;
    }

    @Override
    public SerializerHandler<EcsEntityHolder> serializerHandler() {
        return SERIALIZER_HANDLER;
    }

    @Override
    public SyncHandler<EcsEntityHolder> syncHandler(boolean fullPatch) {
        return fullPatch ? FULL_PATCH_SYNC_HANDLER : PARTIAL_PATCH_SYNC_HANDLER;
    }
}
