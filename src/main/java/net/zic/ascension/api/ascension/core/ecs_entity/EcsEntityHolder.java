package net.zic.ascension.api.ascension.core.ecs_entity;

import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.rpg_engine.source.data_source.DataSourceInstance;
import net.zic.ascension.impl.core.component.AddEcsEntitiesComponent;
import net.zic.ascension.impl.core.component.MultiEvolutionComponent;
import net.zic.ascension.impl.core.component.RequirementComponent;
import net.zic.zenithlib.network.ByteBufHelpers;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

public class EcsEntityHolder implements DataSourceInstance<EcsEntityDataSource> {
    private final Map<Identifier, EcsEntityInstance> ecsEntities = new HashMap<>();

    // Server-only event recheck tracking keyed by primitive invariant index (zero
    // Integer boxing)
    private final Map<Class<? extends OriginSourceEvent>, IntSet> recheckMap = new HashMap<>();
    private final Int2ObjectMap<Set<Class<? extends OriginSourceEvent>>> reverseRecheckMap = new Int2ObjectOpenHashMap<>();

    /**
     * Tracks load order and stable primitive invariant indices for save unwinding
     * across
     * entity evolutions. Index 0 is unused so valid indices are >= 1.
     */
    protected final List<EcsEntityInstance> loadedOrder = new ArrayList<>();
    private final List<@Nullable EcsEntityInstance> indexedInstances = new ArrayList<>();
    private final Int2ObjectMap<IntSet> aliasedIndices = new Int2ObjectOpenHashMap<>();
    private int activeIndexedCount = 0;

    // Sync state: LinkedHashSet preserves deterministic load/insertion order for
    // partial patches
    private final Set<Identifier> dirtyEcsEntities = new LinkedHashSet<>();
    private final Set<Identifier> removedEcsEntities = new LinkedHashSet<>();

    // So we don't infinitely loop when we're devolving, sometimes
    private final Set<Identifier> revokingEntities = new HashSet<>();

    private int activeAddEntityCount = 0;

    public EcsEntityHolder() {
        indexedInstances.add(null); // Reserve index 0 so valid indices start at 1
    }

    public boolean hasAnyAddEntities() {
        return activeAddEntityCount > 0;
    }

    public void beginRevoking(Identifier id) {
        revokingEntities.add(id);
    }

    public void endRevoking(Identifier id) {
        revokingEntities.remove(id);
    }

    public boolean isRevoking(Identifier id) {
        return revokingEntities.contains(id);
    }

    // ──OriginSourceEvent Dispatch─────────────────────────────────────────────

    public <E extends OriginSourceEvent> void dispatchEvent(E event, BiConsumer<EcsEntityInstance, E> handler) {
        IntSet indices = recheckMap.get(event.getClass());
        if (indices == null || indices.isEmpty()) {
            return;
        }

        int[] snapshot = indices.toIntArray();
        for (int index : snapshot) {
            EcsEntityInstance instance = getIndexedDirect(index);
            if (instance != null && instance.getInvariantIndex() >= 1) {
                handler.accept(instance, event);
            }
        }
    }

    public <E extends OriginSourceEvent> void dispatchEventHierarchy(E event,
            BiConsumer<EcsEntityInstance, E> handler) {
        if (recheckMap.isEmpty()) {
            return;
        }

        List<Class<? extends OriginSourceEvent>> matchedKeys = EcsEntityEventRouter
                .getMatchingRegisteredKeys(event.getClass());
        if (matchedKeys.isEmpty()) {
            return;
        }

        if (matchedKeys.size() == 1) {
            IntSet indices = recheckMap.get(matchedKeys.getFirst());
            if (indices == null || indices.isEmpty()) {
                return;
            }
            int[] snapshot = indices.toIntArray();
            for (int index : snapshot) {
                EcsEntityInstance instance = getIndexedDirect(index);
                if (instance != null && instance.getInvariantIndex() >= 1) {
                    handler.accept(instance, event);
                }
            }
            return;
        }

        IntSet matchedIndices = new IntLinkedOpenHashSet();
        for (Class<? extends OriginSourceEvent> key : matchedKeys) {
            IntSet indices = recheckMap.get(key);
            if (indices != null) {
                matchedIndices.addAll(indices);
            }
        }

        IntIterator it = matchedIndices.iterator();
        while (it.hasNext()) {
            int index = it.nextInt();
            EcsEntityInstance instance = getIndexedDirect(index);
            if (instance != null && instance.getInvariantIndex() >= 1) {
                handler.accept(instance, event);
            }
        }
    }

    public List<EcsEntityInstance> getInstancesForOriginSourceEvent(Class<? extends OriginSourceEvent> eventClass) {
        IntSet indices = recheckMap.get(eventClass);
        if (indices == null || indices.isEmpty()) {
            return Collections.emptyList();
        }

        List<EcsEntityInstance> result = new ArrayList<>(indices.size());
        IntIterator it = indices.iterator();
        while (it.hasNext()) {
            EcsEntityInstance instance = getIndexedDirect(it.nextInt());
            if (instance != null) {
                result.add(instance);
            }
        }
        return result;
    }

    // ──Internal Index & Listener Registration────────────────────────────────

    private @Nullable EcsEntityInstance getIndexedDirect(int index) {
        return (index >= 1 && index < indexedInstances.size()) ? indexedInstances.get(index) : null;
    }

    private int assignInvariantIndex(EcsEntityInstance instance) {
        int existing = instance.getInvariantIndex();
        if (existing >= 1 && existing < indexedInstances.size() && indexedInstances.get(existing) == instance) {
            return existing;
        }
        int index = indexedInstances.size();
        indexedInstances.add(instance);
        instance.setInvariantIndex(index);
        activeIndexedCount++;
        return index;
    }

    private void registerRecheckOriginSourceEvents(int index, EcsEntityInstance instance) {
        Set<Class<? extends OriginSourceEvent>> reverseSet = new HashSet<>();
        instance.getComponentHolder().getComponentInstances().forEach(c -> {
            c.getComponent().recheckOn().forEach(event -> {
                EcsEntityEventRouter.ensureEventRegistered(event);
                recheckMap.computeIfAbsent(event, k -> new IntOpenHashSet()).add(index);
                reverseSet.add(event);
            });
        });
        if (!reverseSet.isEmpty()) {
            reverseRecheckMap.put(index, reverseSet);
        }
    }

    private void unregisterRecheckOriginSourceEvents(int index) {
        Set<Class<? extends OriginSourceEvent>> events = reverseRecheckMap.remove(index);
        if (events != null) {
            for (Class<? extends OriginSourceEvent> event : events) {
                IntSet listeners = recheckMap.get(event);
                if (listeners != null) {
                    listeners.remove(index);
                    if (listeners.isEmpty()) {
                        recheckMap.remove(event);
                    }
                }
            }
        }
    }

    private void addInstance(EcsEntityInstance instance) {
        int index = assignInvariantIndex(instance);
        registerRecheckOriginSourceEvents(index, instance);
    }

    public boolean replaceEcsEntities(Set<Identifier> previous, EcsEntityInstance replacement) {
        if (replacement == null || previous.isEmpty() || hasEcsEntity(replacement.getEcsEntityId())
                || hadEcsEntity(replacement.getEcsEntityId())
                || isSuspended(replacement.getEcsEntityId())
                || !ecsEntities.keySet().containsAll(previous)) {
            return false;
        }

        EcsEntityInstance snapshot = pendingChildSnapshots.remove(replacement.getEcsEntityId());
        if (snapshot != null) {
            replacement = snapshot;
        }

        IntSet collectedAliases = new IntOpenHashSet();
        for (Identifier prevId : previous) {
            EcsEntityInstance prevInstance = getEcsEntity(prevId);
            if (prevInstance != null) {
                unwoundArchive.putIfAbsent(prevId, prevInstance);
                int index = prevInstance.getInvariantIndex();
                if (index >= 1) {
                    collectedAliases.add(index);
                    IntSet inherited = aliasedIndices.get(index);
                    if (inherited != null) {
                        collectedAliases.addAll(inherited);
                    }
                }
            }
            removeEcsEntityInternal(prevId);
        }

        Identifier replacementId = replacement.getEcsEntityId();
        loadedOrder.add(replacement);
        ecsEntities.put(replacementId, replacement);
        if (replacement.getEcsEntity().hasAddEntities()) {
            activeAddEntityCount++;
        }

        int newIndex = assignInvariantIndex(replacement);
        registerRecheckOriginSourceEvents(newIndex, replacement);
        attachAncestorEvolutionEvents(replacement);
        if (!collectedAliases.isEmpty()) {
            IntIterator it = collectedAliases.iterator();
            while (it.hasNext()) {
                int aliasIndex = it.nextInt();
                if (aliasIndex >= 1 && aliasIndex < indexedInstances.size()) {
                    indexedInstances.set(aliasIndex, replacement);
                }
            }
            aliasedIndices.put(newIndex, collectedAliases);
        }
        removedEcsEntities.remove(replacementId);
        dirtyEcsEntities.add(replacementId);
        return true;
    }

    public boolean addEcsEntity(EcsEntityInstance instance) {
        if (instance == null || hasEcsEntity(instance.getEcsEntityId())
                || hadEcsEntity(instance.getEcsEntityId())
                || isSuspended(instance.getEcsEntityId())) {
            return false;
        }
        if (instance.getEcsEntity().hasAddEntities()) {
            activeAddEntityCount++;
        }
        Identifier ecsEntity = instance.getEcsEntityId();
        loadedOrder.add(instance);
        ecsEntities.put(ecsEntity, instance);
        addInstance(instance);
        removedEcsEntities.remove(ecsEntity);
        dirtyEcsEntities.add(ecsEntity);
        return true;
    }

    public Boolean removeEcsEntityFinal(Identifier ecsEntity) {
        boolean removed = removeEcsEntityInternal(ecsEntity);
        boolean hadUnwound = unwoundArchive.containsKey(ecsEntity)
                || evolutionHistory.stream()
                        .anyMatch(r -> r.targetId().equals(ecsEntity) || r.consumedIds().contains(ecsEntity));
        if (!removed && !hadUnwound) {
            return false;
        }
        purgeEvolutionChain(ecsEntity);
        return true;
    }

    private boolean removeEcsEntityInternal(Identifier ecsEntity) {
        EcsEntityInstance instance = ecsEntities.remove(ecsEntity);
        boolean wasSuspended = false;
        if (instance == null) {
            instance = suspendedArchive.remove(ecsEntity);
            wasSuspended = instance != null;
        }
        if (instance == null) {
            return false;
        }
        EcsEntityDataSource.clearInitialized(this, ecsEntity);
        if (!wasSuspended) {
            if (instance.getEcsEntity().hasAddEntities()) {
                activeAddEntityCount = Math.max(0, activeAddEntityCount - 1);
            }
            loadedOrder.remove(instance);
            dirtyEcsEntities.remove(ecsEntity);
            removedEcsEntities.add(ecsEntity);
        }
        int index = instance.getInvariantIndex();
        instance.setInvariantIndex(-1);
        if (index >= 1) {
            activeIndexedCount = Math.max(0, activeIndexedCount - 1);
            unregisterRecheckOriginSourceEvents(index);
            if (index < indexedInstances.size()) {
                indexedInstances.set(index, null);
            }
            IntSet aliases = aliasedIndices.remove(index);
            if (aliases != null) {
                IntIterator it = aliases.iterator();
                while (it.hasNext()) {
                    int aliasIndex = it.nextInt();
                    if (aliasIndex >= 1 && aliasIndex < indexedInstances.size()) {
                        indexedInstances.set(aliasIndex, null);
                    }
                }
            }
        }
        return true;
    }

    private void purgeEvolutionChain(Identifier rootPurgedId) {
        Set<Identifier> purgedIds = new HashSet<>();
        purgedIds.add(rootPurgedId);
        unwoundArchive.remove(rootPurgedId);
        boolean changed;
        do {
            changed = false;
            Iterator<EvolutionRecord> it = evolutionHistory.iterator();
            while (it.hasNext()) {
                EvolutionRecord record = it.next();
                if (purgedIds.contains(record.targetId())
                        || !Collections.disjoint(purgedIds, record.consumedIds())) {
                    purgedIds.add(record.targetId());
                    purgedIds.addAll(record.consumedIds());
                    unwoundArchive.remove(record.targetId());
                    record.consumedIds().forEach(unwoundArchive::remove);
                    it.remove();
                    changed = true;
                }
            }
        } while (changed);
    }

    public @Nullable Identifier findActiveEvolvedDescendant(Identifier archivedId) {
        if (!hadEcsEntity(archivedId)) {
            return null;
        }
        if (EvolutionGraph.get().getTransitiveDescendants(archivedId).isEmpty()) {
            return null;
        }
        Set<Identifier> chain = new HashSet<>();
        chain.add(archivedId);
        Identifier latestActive = null;
        for (EvolutionRecord record : evolutionHistory) {
            if (!Collections.disjoint(chain, record.consumedIds())) {
                chain.add(record.targetId());
                if (hasEcsEntity(record.targetId())) {
                    latestActive = record.targetId();
                }
            }
        }
        return latestActive;
    }

    public boolean hasEcsEntity(Identifier ecsEntity) {
        return ecsEntities.containsKey(ecsEntity);
    }

    public @Nullable EcsEntityInstance getEcsEntity(Identifier ecsEntity) {
        return ecsEntities.get(ecsEntity);
    }

    public @Nullable Integer getInvarientIndex(Identifier ecsEntity) {
        EcsEntityInstance instance = getEcsEntity(ecsEntity);
        return instance != null && instance.getInvariantIndex() >= 1 ? instance.getInvariantIndex() : null;
    }

    public @Nullable Integer getInvarientIndex(EcsEntityInstance ecsEntity) {
        return (ecsEntity != null && ecsEntity.getInvariantIndex() >= 1) ? ecsEntity.getInvariantIndex() : null;
    }

    public @Nullable EcsEntityInstance getByInvarientIndex(int index) {
        return getIndexedDirect(index);
    }

    public Collection<Identifier> getEcsEntityIds() {
        return Collections.unmodifiableSet(ecsEntities.keySet());
    }

    public Collection<EcsEntityInstance> getEcsEntities() {
        return Collections.unmodifiableCollection(ecsEntities.values());
    }

    public Collection<EcsEntityInstance> getEcsEntityInstances() {
        return Collections.unmodifiableCollection(ecsEntities.values());
    }

    public void markEcsEntityDirty(Identifier ecsEntity) {
        if (hasEcsEntity(ecsEntity)) {
            dirtyEcsEntities.add(ecsEntity);
        }
    }

    // ──Evolution Unwind & Replay State─────────────────────────────────────────
    public record EvolutionRecord(Set<Identifier> consumedIds, Identifier targetId) {
    }

    private final List<EvolutionRecord> evolutionHistory = new ArrayList<>();
    private final Map<Identifier, EcsEntityInstance> unwoundArchive = new HashMap<>();
    private final List<EvolutionRecord> pendingReplayEvolutions = new ArrayList<>();
    private final Map<Identifier, EcsEntityInstance> pendingChildSnapshots = new HashMap<>();
    private final Map<Identifier, EcsEntityInstance> suspendedArchive = new HashMap<>();

    public boolean isSuspended(Identifier id) {
        return suspendedArchive.containsKey(id);
    }

    public @Nullable EcsEntityInstance getSuspendedEcsEntity(Identifier id) {
        return suspendedArchive.get(id);
    }

    public Collection<EcsEntityInstance> getSuspendedEntities() {
        return Collections.unmodifiableCollection(suspendedArchive.values());
    }

    public boolean hasAllEcsEntities(Collection<Identifier> ids) {
        return ecsEntities.keySet().containsAll(ids);
    }

    public boolean hadEcsEntity(Identifier id) {
        return unwoundArchive.containsKey(id);
    }

    public void clearEvolutionHistory() {
        evolutionHistory.clear();
    }

    public void clearUnwoundArchive() {
        unwoundArchive.clear();
    }

    public List<EvolutionRecord> getEvolutionHistory() {
        return Collections.unmodifiableList(evolutionHistory);
    }

    Map<Identifier, EcsEntityInstance> getUnwoundArchive() {
        return Collections.unmodifiableMap(unwoundArchive);
    }

    public void setPendingChildSnapshots(Map<Identifier, EcsEntityInstance> snapshots) {
        pendingChildSnapshots.clear();
        pendingChildSnapshots.putAll(snapshots);
    }

    public boolean checkWithArchivedConsumed(
            Identifier targetEntityId,
            Set<Identifier> directConsumedIds,
            java.util.function.BooleanSupplier check) {
        Set<Identifier> precomputedAncestors = EvolutionGraph.get().getTransitiveAncestors(targetEntityId);
        Set<Identifier> allToRestore = precomputedAncestors.isEmpty()
                ? directConsumedIds
                : precomputedAncestors;
        Map<Identifier, EcsEntityInstance> temporarilyRestored = new HashMap<>();
        for (Identifier id : allToRestore) {
            if (!ecsEntities.containsKey(id)) {
                EcsEntityInstance archived = unwoundArchive.get(id);
                if (archived != null) {
                    ecsEntities.put(id, archived);
                    temporarilyRestored.put(id, archived);
                }
            }
        }
        try {
            return check.getAsBoolean();
        } finally {
            for (Identifier id : temporarilyRestored.keySet()) {
                ecsEntities.remove(id);
            }
        }
    }

    public void applyPendingChildData(EcsEntityInstance instance) {
        if (instance == null) {
            return;
        }
        EcsEntityInstance snapshot = pendingChildSnapshots.remove(instance.getEcsEntityId());
        if (snapshot != null) {
            instance.getComponentHolder().overlayComponents(snapshot.getComponentHolder().getComponentSnapshot());
        }
    }

    public void clearPendingChildSnapshots() {
        pendingChildSnapshots.clear();
    }

    public void setPendingReplayEvolutions(List<EvolutionRecord> pending) {
        pendingReplayEvolutions.clear();
        pendingReplayEvolutions.addAll(pending);
    }

    public List<EvolutionRecord> consumePendingReplayEvolutions() {
        List<EvolutionRecord> copy = List.copyOf(pendingReplayEvolutions);
        pendingReplayEvolutions.clear();
        return copy;
    }

    public void archiveForUnwind(EcsEntityInstance instance) {
        if (instance != null) {
            unwoundArchive.put(instance.getEcsEntityId(), instance);
        }
    }

    public void recordEvolutionHistory(EvolutionRecord record) {
        evolutionHistory.add(record);
        EcsEntityInstance target = getEcsEntity(record.targetId());
        if (target != null) {
            attachAncestorEvolutionEvents(target);
        }
    }

    public void replayPendingEvolutions(
            Function<Identifier, @Nullable EcsEntityInstance> factory,
            java.util.function.BiPredicate<EcsEntityInstance, EvolutionRecord> canReplayCheck,
            BiConsumer<EcsEntityInstance, Boolean> onConsumed,
            Runnable afterEachEvolution) {
        List<EvolutionRecord> pending = new ArrayList<>(consumePendingReplayEvolutions());
        if (pending.isEmpty()) {
            return;
        }
        boolean progressed;
        do {
            progressed = false;
            Iterator<EvolutionRecord> it = pending.iterator();
            while (it.hasNext()) {
                EvolutionRecord record = it.next();
                Set<Identifier> consumedIds = record.consumedIds();
                Identifier targetId = record.targetId();
                if (consumedIds.isEmpty() || !ecsEntities.keySet().containsAll(consumedIds)) {
                    continue;
                }
                if (hasEcsEntity(targetId)) {
                    AscensionCraft.LOGGER.warn("Skipping evolutionHistory record for {} because target already exists",
                            targetId);
                    it.remove();
                    continue;
                }
                EcsEntityInstance parentInstance = null;
                List<Map.Entry<EcsEntityInstance, Boolean>> consumedEntries = new ArrayList<>(consumedIds.size());
                for (Identifier parentId : consumedIds) {
                    EcsEntityInstance candidate = ecsEntities.get(parentId);
                    if (candidate != null) {
                        boolean wasInitialized = EcsEntityDataSource.isInitialized(this, parentId);
                        consumedEntries.add(Map.entry(candidate, wasInitialized));
                        if (parentInstance == null && canReplayCheck.test(candidate, record)) {
                            parentInstance = candidate;
                        }
                    }
                }
                if (parentInstance == null) {
                    continue;
                }
                EcsEntityInstance evolvedInstance = factory.apply(targetId);
                if (evolvedInstance == null) {
                    it.remove();
                    continue;
                }
                if (replaceEcsEntities(consumedIds, evolvedInstance)) {
                    applyPendingChildData(evolvedInstance);
                    for (Map.Entry<EcsEntityInstance, Boolean> entry : consumedEntries) {
                        onConsumed.accept(entry.getKey(), entry.getValue());
                    }
                    recordEvolutionHistory(record);
                    it.remove();
                    progressed = true;
                    afterEachEvolution.run();
                }
            }
        } while (progressed && !pending.isEmpty());
        for (EvolutionRecord skipped : pending) {
            AscensionCraft.LOGGER.warn("Skipping broken/ineligible evolutionHistory record for {}", skipped.targetId());
        }
    }

    public List<EcsEntityInstance> getUnwoundRootEntities() {
        List<EcsEntityInstance> working = new ArrayList<>(loadedOrder);
        working.addAll(suspendedArchive.values());
        for (int i = evolutionHistory.size() - 1; i >= 0; i--) {
            EvolutionRecord record = evolutionHistory.get(i);
            int targetIdx = -1;
            for (int j = 0; j < working.size(); j++) {
                if (working.get(j).getEcsEntityId().equals(record.targetId())) {
                    targetIdx = j;
                    break;
                }
            }
            if (targetIdx == -1) {
                continue;
            }
            List<EcsEntityInstance> restoredParents = new ArrayList<>(record.consumedIds().size());
            boolean allParentsArchived = true;
            for (Identifier parentId : record.consumedIds()) {
                EcsEntityInstance archived = unwoundArchive.get(parentId);
                if (archived == null) {
                    allParentsArchived = false;
                    break;
                }
                boolean alreadyPresent = false;
                for (EcsEntityInstance existing : working) {
                    if (existing.getEcsEntityId().equals(parentId)) {
                        alreadyPresent = true;
                        break;
                    }
                }
                if (!alreadyPresent) {
                    restoredParents.add(archived);
                }
            }
            if (allParentsArchived) {
                working.remove(targetIdx);
                working.addAll(targetIdx, restoredParents);
            }
        }
        Set<Identifier> addedChildIds = new HashSet<>();
        for (EcsEntityInstance instance : working) {
            collectAddedChildren(instance, addedChildIds);
        }
        for (EvolutionRecord record : evolutionHistory) {
            for (Identifier consumedId : record.consumedIds()) {
                EcsEntityInstance archived = unwoundArchive.get(consumedId);
                if (archived != null) {
                    collectAddedChildren(archived, addedChildIds);
                }
            }
        }
        List<EcsEntityInstance> roots = new ArrayList<>();
        for (EcsEntityInstance instance : working) {
            if (!addedChildIds.contains(instance.getEcsEntityId())) {
                roots.add(instance);
            }
        }
        return roots;
    }

    public void evaluateAutomaticEvolutions(
            OriginSource source,
            Function<Identifier, @Nullable EcsEntityInstance> factory,
            BiConsumer<EcsEntityInstance, Boolean> onConsumed,
            Runnable afterEachEvolution) {
        Set<Identifier> blockedTargets = new HashSet<>();
        for (EvolutionRecord record : evolutionHistory) {
            blockedTargets.addAll(record.consumedIds());
        }
        boolean progressed;
        do {
            progressed = false;
            for (EcsEntityInstance candidate : List.copyOf(loadedOrder)) {
                Identifier candidateId = candidate.getEcsEntityId();
                if (!hasEcsEntity(candidateId)) {
                    continue;
                }
                EcsComponentInstance<?> compInst = candidate.getComponentHolder()
                        .getComponent(MultiEvolutionComponent.getIdentifier());
                if (compInst == null
                        || !(compInst.getComponent() instanceof MultiEvolutionComponent evo)
                        || evo.isManual()
                        || !evo.canEvolve(source, this, candidate)) {
                    continue;
                }
                Identifier targetId = evo.getTargetEntity();
                if (blockedTargets.contains(targetId) || hasEcsEntity(targetId)) {
                    continue;
                }
                Set<Identifier> consumedIds = evo.getConsumedEntities(candidate);
                if (consumedIds.isEmpty() || !ecsEntities.keySet().containsAll(consumedIds)) {
                    continue;
                }
                EcsEntityInstance evolvedInstance = factory.apply(targetId);
                if (evolvedInstance == null) {
                    continue;
                }
                applyPendingChildData(evolvedInstance);
                List<Map.Entry<EcsEntityInstance, Boolean>> consumedEntries = new ArrayList<>(consumedIds.size());
                for (Identifier parentId : consumedIds) {
                    EcsEntityInstance prev = ecsEntities.get(parentId);
                    if (prev != null) {
                        consumedEntries.add(Map.entry(prev, EcsEntityDataSource.isInitialized(this, parentId)));
                    }
                }
                if (replaceEcsEntities(consumedIds, evolvedInstance)) {
                    for (Map.Entry<EcsEntityInstance, Boolean> entry : consumedEntries) {
                        onConsumed.accept(entry.getKey(), entry.getValue());
                    }
                    blockedTargets.addAll(consumedIds);
                    recordEvolutionHistory(new EvolutionRecord(consumedIds, targetId));
                    progressed = true;
                    afterEachEvolution.run();
                    break;
                }
            }
        } while (progressed);
    }

    public boolean shouldAutoDevolve(OriginSource source, Identifier targetId) {
        if (evolutionHistory.isEmpty())
            return false;

        if (source == null || targetId == null || !hasEcsEntity(targetId)) {
            return false;
        }

        Set<Identifier> chainTargets = new HashSet<>();
        chainTargets.add(targetId);

        for (int i = evolutionHistory.size() - 1; i >= 0; i--) {
            EvolutionRecord record = evolutionHistory.get(i);
            if (!chainTargets.contains(record.targetId())) {
                continue;
            }

            boolean anyManual = false;
            for (Identifier parentId : record.consumedIds()) {
                EcsEntityInstance archived = unwoundArchive.get(parentId);
                if (archived == null) {
                    continue;
                }
                EcsComponentInstance<?> compInst = archived.getComponentHolder()
                        .getComponent(MultiEvolutionComponent.getIdentifier());
                if (compInst != null
                        && compInst.getComponent() instanceof MultiEvolutionComponent evo
                        && evo.getTargetEntity().equals(record.targetId())) {
                    if (evo.isManual()) {
                        anyManual = true;
                    } else {
                        if (!evo.isConditionStillMet(source, archived)) {
                            return true;
                        }
                        EcsComponentInstance<?> reqInst = archived.getComponentHolder()
                                .getComponent(RequirementComponent.getIdentifier());
                        if (reqInst != null
                                && reqInst.getComponent() instanceof RequirementComponent req
                                && !req.isMet(source, archived)) {
                            return true;
                        }
                    }
                }
            }

            if (!anyManual) {
                chainTargets.addAll(record.consumedIds());
            }
        }
        return false;
    }

    private static void collectAddedChildren(EcsEntityInstance instance, Set<Identifier> out) {
        EcsComponentInstance<?> compInstance = instance.getComponentHolder()
                .getComponent(AddEcsEntitiesComponent.getIdentifier());
        if (compInstance != null && compInstance.getData() instanceof AddEcsEntitiesComponent.Data addData) {
            out.addAll(addData.getAddedChildren());
        }
    }

    // ──Raw Manipulation────────────────────────────────────────────────────────
    public boolean mutateEcsEntity(Identifier ecsEntity, Consumer<EcsEntityInstance> mutator) {
        EcsEntityInstance instance = ecsEntities.get(ecsEntity);
        if (instance == null) {
            return false;
        }
        int index = instance.getInvariantIndex();
        if (index >= 1) {
            unregisterRecheckOriginSourceEvents(index);
        }
        mutator.accept(instance);
        if (index >= 1) {
            registerRecheckOriginSourceEvents(index, instance);
            attachAncestorEvolutionEvents(instance);
        }
        Identifier newId = instance.getEcsEntityId();
        if (!ecsEntity.equals(newId)) {
            ecsEntities.remove(ecsEntity);
            dirtyEcsEntities.remove(ecsEntity);
            removedEcsEntities.add(ecsEntity);
            EcsEntityInstance overwritten = ecsEntities.get(newId);
            if (overwritten != null) {
                int overwrittenIndex = overwritten.getInvariantIndex();
                IntSet inheritedAliases = overwrittenIndex >= 1
                        ? aliasedIndices.get(overwrittenIndex)
                        : null;
                IntSet transferredAliases = new IntOpenHashSet();
                if (overwrittenIndex >= 1) {
                    transferredAliases.add(overwrittenIndex);
                }
                if (inheritedAliases != null) {
                    transferredAliases.addAll(inheritedAliases);
                }
                removeEcsEntityInternal(newId);
                purgeEvolutionChain(newId);
                if (index >= 1 && !transferredAliases.isEmpty()) {
                    IntIterator it = transferredAliases.iterator();
                    while (it.hasNext()) {
                        int aliasIndex = it.nextInt();
                        if (aliasIndex >= 1 && aliasIndex < indexedInstances.size()) {
                            indexedInstances.set(aliasIndex, instance);
                        }
                    }
                    aliasedIndices.computeIfAbsent(index, k -> new IntOpenHashSet()).addAll(transferredAliases);
                }
            }
            if (EcsEntityDataSource.clearInitialized(this, ecsEntity)) {
                EcsEntityDataSource.markInitialized(this, newId);
            }
            remapEvolutionId(ecsEntity, newId);
            ecsEntities.put(newId, instance);
        }
        removedEcsEntities.remove(newId);
        dirtyEcsEntities.add(newId);
        return true;
    }

    private void remapEvolutionId(Identifier oldId, Identifier newId) {
        EcsEntityInstance archived = unwoundArchive.remove(oldId);
        if (archived != null) {
            unwoundArchive.putIfAbsent(newId, archived);
        }
        for (int i = 0; i < evolutionHistory.size(); i++) {
            EvolutionRecord record = evolutionHistory.get(i);
            boolean targetChanged = record.targetId().equals(oldId);
            boolean consumedChanged = record.consumedIds().contains(oldId);
            if (targetChanged || consumedChanged) {
                Identifier updatedTarget = targetChanged ? newId : record.targetId();
                Set<Identifier> updatedConsumed = record.consumedIds();
                if (consumedChanged) {
                    updatedConsumed = new LinkedHashSet<>(record.consumedIds());
                    updatedConsumed.remove(oldId);
                    updatedConsumed.add(newId);
                    updatedConsumed = Collections.unmodifiableSet(updatedConsumed);
                }
                evolutionHistory.set(i, new EvolutionRecord(updatedConsumed, updatedTarget));
            }
        }
    }

    public record DevolutionResult(
            List<EcsEntityInstance> removedInstances,
            List<EcsEntityInstance> restoredInstances) {
    }

    public @Nullable DevolutionResult devolveEcsEntity(Identifier targetId) {
        if (targetId == null || !hasEcsEntity(targetId)) {
            return null;
        }
        EcsEntityInstance targetInstance = getEcsEntity(targetId);
        if (targetInstance == null) {
            return null;
        }
        List<EcsEntityInstance> allRemoved = new ArrayList<>();
        List<EcsEntityInstance> childRestoredCoParents = new ArrayList<>();
        EcsComponentInstance<?> targetAddComp = targetInstance.getComponentHolder()
                .getComponent(AddEcsEntitiesComponent.getIdentifier());
        if (targetAddComp != null && targetAddComp.getData() instanceof AddEcsEntitiesComponent.Data addData) {
            for (Identifier childId : List.copyOf(addData.getAddedChildren())) {
                Identifier activeDesc = findActiveEvolvedDescendant(childId);
                while (activeDesc != null) {
                    DevolutionResult childRes = devolveEcsEntity(activeDesc);
                    if (childRes == null) {
                        break;
                    }
                    allRemoved.addAll(childRes.removedInstances());
                    for (EcsEntityInstance restored : childRes.restoredInstances()) {
                        if (!restored.getEcsEntityId().equals(childId)) {
                            childRestoredCoParents.add(restored);
                        }
                    }
                    activeDesc = findActiveEvolvedDescendant(childId);
                }
            }
        }
        int recordIdx = -1;
        for (int i = evolutionHistory.size() - 1; i >= 0; i--) {
            if (evolutionHistory.get(i).targetId().equals(targetId)) {
                recordIdx = i;
                break;
            }
        }
        if (recordIdx == -1) {
            return null;
        }
        EvolutionRecord record = evolutionHistory.get(recordIdx);
        List<EcsEntityInstance> restoredParents = new ArrayList<>(record.consumedIds().size());
        for (Identifier parentId : record.consumedIds()) {
            EcsEntityInstance archived = unwoundArchive.get(parentId);
            if (archived == null) {
                return null;
            }
            if (!hasEcsEntity(parentId)) {
                restoredParents.add(archived);
            }
        }
        int insertIdx = Math.max(0, loadedOrder.indexOf(targetInstance));
        for (Identifier remId : collectSubtreeToRemove(targetId)) {
            EcsEntityInstance remInst = getEcsEntity(remId);
            if (remInst != null && removeEcsEntityInternal(remId)) {
                allRemoved.add(remInst);
                if (!remId.equals(targetId)) {
                    purgeEvolutionChain(remId);
                }
            }
        }
        evolutionHistory.remove(recordIdx);
        unwoundArchive.remove(targetId);
        for (Identifier parentId : record.consumedIds()) {
            unwoundArchive.remove(parentId);
        }
        int currentInsert = Math.min(insertIdx, loadedOrder.size());
        for (EcsEntityInstance parent : restoredParents) {
            if (parent.getEcsEntity().hasAddEntities()) {
                activeAddEntityCount++;
            }
            Identifier parentId = parent.getEcsEntityId();
            loadedOrder.add(currentInsert++, parent);
            ecsEntities.put(parentId, parent);
            addInstance(parent);
            attachAncestorEvolutionEvents(parent);
            removedEcsEntities.remove(parentId);
            dirtyEcsEntities.add(parentId);
        }
        for (EcsEntityInstance coParent : childRestoredCoParents) {
            if (hasEcsEntity(coParent.getEcsEntityId())) {
                restoredParents.add(coParent);
            }
        }
        return new DevolutionResult(allRemoved, restoredParents);
    }

    private void attachAncestorEvolutionEvents(EcsEntityInstance instance) {
        if (evolutionHistory.isEmpty()) {
            return;
        }
        int index = instance.getInvariantIndex();
        if (index < 1) {
            return;
        }
        Set<Identifier> chainTargets = new HashSet<>();
        chainTargets.add(instance.getEcsEntityId());
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>();
        for (int i = evolutionHistory.size() - 1; i >= 0; i--) {
            EvolutionRecord record = evolutionHistory.get(i);
            if (!chainTargets.contains(record.targetId())) {
                continue;
            }
            boolean anyManual = false;
            for (EvolutionGraph.Edge edge : EvolutionGraph.get().getIncomingEdges(record.targetId())) {
                if (edge.consumedIds().equals(record.consumedIds())) {
                    if (edge.manual()) {
                        anyManual = true;
                    } else {
                        events.addAll(edge.recheckEvents());
                    }
                }
            }
            if (!anyManual) {
                for (Identifier parentId : record.consumedIds()) {
                    EcsEntityInstance archived = unwoundArchive.get(parentId);
                    if (archived != null) {
                        EcsComponentInstance<?> reqInst = archived.getComponentHolder()
                                .getComponent(RequirementComponent.getIdentifier());
                        if (reqInst != null && reqInst.getComponent() instanceof RequirementComponent req) {
                            events.addAll(req.recheckOn());
                        }
                    }
                }
                chainTargets.addAll(record.consumedIds());
            }
        }
        for (Class<? extends OriginSourceEvent> event : events) {
            EcsEntityEventRouter.ensureEventRegistered(event);
            recheckMap.computeIfAbsent(event, k -> new IntOpenHashSet()).add(index);
            reverseRecheckMap.computeIfAbsent(index, k -> new HashSet<>()).add(event);
        }
    }

    public Collection<Identifier> collectSubtreeToRemove(Identifier rootId) {
        Set<Identifier> out = new LinkedHashSet<>();
        collectSubtreeInternal(rootId, out, new HashSet<>());
        return out;
    }

    private void collectSubtreeInternal(Identifier parentId, Set<Identifier> out, Set<Identifier> visited) {
        if (!visited.add(parentId)) {
            return;
        }
        EcsEntityInstance inst = ecsEntities.get(parentId);
        if (inst == null) {
            inst = unwoundArchive.get(parentId);
        }
        if (inst == null) {
            inst = suspendedArchive.get(parentId);
        }
        if (inst == null) {
            return;
        }
        if (hasEcsEntity(parentId) || isSuspended(parentId)) {
            out.add(parentId);
        }
        EcsComponentInstance<?> compInst = inst.getComponentHolder()
                .getComponent(AddEcsEntitiesComponent.getIdentifier());
        if (compInst != null && compInst.getData() instanceof AddEcsEntitiesComponent.Data addData) {
            for (Identifier childId : addData.getAddedChildren()) {
                Identifier activeDesc = (hasEcsEntity(childId) || isSuspended(childId))
                        ? null
                        : findActiveEvolvedDescendant(childId);
                if (activeDesc != null) {
                    collectSubtreeInternal(activeDesc, out, visited);
                }
                collectSubtreeInternal(childId, out, visited);
            }
        }
    }

    public boolean suspendEcsEntity(Identifier id) {
        EcsEntityInstance instance = ecsEntities.remove(id);
        if (instance == null) {
            return false;
        }
        if (instance.getEcsEntity().hasAddEntities()) {
            activeAddEntityCount = Math.max(0, activeAddEntityCount - 1);
        }
        loadedOrder.remove(instance);
        dirtyEcsEntities.remove(id);
        removedEcsEntities.add(id);
        suspendedArchive.put(id, instance);
        EcsEntityDataSource.clearInitialized(this, id);
        return true;
    }

    public boolean unsuspendEcsEntity(Identifier id) {
        EcsEntityInstance instance = suspendedArchive.remove(id);
        if (instance == null || hasEcsEntity(id) || hadEcsEntity(id)) {
            return false;
        }
        if (instance.getEcsEntity().hasAddEntities()) {
            activeAddEntityCount++;
        }
        loadedOrder.add(instance);
        ecsEntities.put(id, instance);
        removedEcsEntities.remove(id);
        dirtyEcsEntities.add(id);
        instance.getComponentHolder().getComponentInstances()
                .forEach(c -> instance.getComponentHolder().markComponentDirty(c.getComponentId()));
        return true;
    }

    public void clearForLoad() {
        for (int i = 1; i < indexedInstances.size(); i++) {
            EcsEntityInstance inst = indexedInstances.get(i);
            if (inst != null) {
                inst.setInvariantIndex(-1);
                unregisterRecheckOriginSourceEvents(i);
            }
        }
        activeAddEntityCount = 0;
        activeIndexedCount = 0;
        ecsEntities.clear();
        loadedOrder.clear();
        indexedInstances.clear();
        indexedInstances.add(null);
        aliasedIndices.clear();
        recheckMap.clear();
        reverseRecheckMap.clear();
        unwoundArchive.clear();
        suspendedArchive.clear();
        evolutionHistory.clear();
        pendingReplayEvolutions.clear();
        pendingChildSnapshots.clear();
        dirtyEcsEntities.clear();
        removedEcsEntities.clear();
        EcsEntityDataSource.clearHolderInitialized(this);
    }

    // ──Sync────────────────────────────────────────────────────────────────────
    void encodeFull(ByteBuf buf, RegistryAccess access) {
        buf.writeInt(loadedOrder.size());
        for (EcsEntityInstance instance : loadedOrder) {
            instance.encodeFull(buf, access);
        }
        clearSyncState();
    }

    void encodePartial(ByteBuf buf, RegistryAccess access) {
        List<EcsEntityInstance> dirtyInstances = new ArrayList<>(dirtyEcsEntities.size());
        for (EcsEntityInstance instance : loadedOrder) {
            if (dirtyEcsEntities.contains(instance.getEcsEntityId())) {
                dirtyInstances.add(instance);
            }
        }
        buf.writeInt(dirtyInstances.size());
        for (EcsEntityInstance instance : dirtyInstances) {
            instance.encodePartial(buf, access);
        }
        ByteBufHelpers.encodeCollection(removedEcsEntities, buf, ByteBufHelpers::encodeIdentifier);
        clearSyncState();
    }

    void decodeFull(ByteBuf buf, RegistryAccess access) {
        ecsEntities.clear();
        loadedOrder.clear();
        decodeInstances(buf, access, true);
        clearSyncState();
    }

    void decodePartial(ByteBuf buf, RegistryAccess access) {
        decodeInstances(buf, access, false);
        ByteBufHelpers.decodeArray(buf, ByteBufHelpers::decodeIdentifier).forEach(id -> {
            EcsEntityInstance removed = ecsEntities.remove(id);
            if (removed != null) {
                loadedOrder.remove(removed);
            }
        });
        clearSyncState();
    }

    private void decodeInstances(ByteBuf buf, RegistryAccess access, boolean fullPatch) {
        int size = buf.readInt();
        for (int i = 0; i < size; i++) {
            if (fullPatch) {
                EcsEntityInstance instance = EcsEntityInstance.decodeFull(buf, access);
                if (instance != null) {
                    EcsEntityInstance previous = ecsEntities.put(instance.getEcsEntityId(), instance);
                    if (previous != null) {
                        loadedOrder.remove(previous);
                    }
                    loadedOrder.add(instance);
                }
            } else {
                EcsEntityInstance.decodePartialInto(buf, access, ecsEntities, created -> {
                    EcsEntityInstance previous = ecsEntities.put(created.getEcsEntityId(), created);
                    if (previous != null) {
                        loadedOrder.remove(previous);
                    }
                    loadedOrder.add(created);
                });
            }
        }
    }

    void clearSyncState() {
        dirtyEcsEntities.clear();
        removedEcsEntities.clear();
    }

    @Override
    public EcsEntityDataSource getDataSource() {
        return CoreDataSources.ECS_ENTITY_DATA_SOURCE.get();
    }

    public List<String> verifyInvariants() {
        return verifyInvariants(false);
    }

    public List<String> verifyInvariants(boolean isClientSide) {
        List<String> errors = new ArrayList<>();
        // 1. ecsEntities <-> loadedOrder bijection
        if (ecsEntities.size() != loadedOrder.size()) {
            errors.add("Size mismatch: ecsEntities=" + ecsEntities.size() + " vs loadedOrder=" + loadedOrder.size());
        }
        Set<Identifier> seenOrderIds = new HashSet<>();
        for (EcsEntityInstance inst : loadedOrder) {
            Identifier id = inst.getEcsEntityId();
            if (!seenOrderIds.add(id)) {
                errors.add("Duplicate entry in loadedOrder: " + id);
            }
            if (ecsEntities.get(id) != inst) {
                errors.add("Instance mismatch between loadedOrder and ecsEntities for: " + id);
            }
        }
        // 2. Active entities, unwoundArchive, and suspendedArchive must be mutually
        // disjoint
        for (Identifier activeId : ecsEntities.keySet()) {
            if (unwoundArchive.containsKey(activeId)) {
                errors.add("Entity is both active and in unwoundArchive: " + activeId);
            }
            if (suspendedArchive.containsKey(activeId)) {
                errors.add("Entity is both active and in suspendedArchive: " + activeId);
            }
        }
        for (Identifier suspendedId : suspendedArchive.keySet()) {
            if (unwoundArchive.containsKey(suspendedId)) {
                errors.add("Entity is both in suspendedArchive and in unwoundArchive: " + suspendedId);
            }
        }
        // 3. Server-only invariant indices & event recheck maps
        if (!isClientSide) {
            int expectedIndexed = ecsEntities.size() + suspendedArchive.size();
            if (activeIndexedCount != expectedIndexed) {
                errors.add("invarientIndices size (" + activeIndexedCount + ") != active + suspended ("
                        + expectedIndexed + ")");
            }
            for (EcsEntityInstance inst : ecsEntities.values()) {
                int idx = inst.getInvariantIndex();
                if (idx < 1) {
                    errors.add("Missing invariant index for active entity: " + inst.getEcsEntityId());
                } else if (getIndexedDirect(idx) != inst) {
                    errors.add(
                            "reverseInvarientIndices mismatch for index " + idx + " (" + inst.getEcsEntityId() + ")");
                }
            }
            for (EcsEntityInstance inst : suspendedArchive.values()) {
                int idx = inst.getInvariantIndex();
                if (idx < 1) {
                    errors.add("Missing invariant index for suspended entity: " + inst.getEcsEntityId());
                } else if (getIndexedDirect(idx) != inst) {
                    errors.add(
                            "reverseInvarientIndices mismatch for suspended index " + idx + " ("
                                    + inst.getEcsEntityId() + ")");
                }
            }
        }
        // 4. EvolutionHistory & unwoundArchive consistency
        for (EvolutionRecord record : evolutionHistory) {
            if (!hasEcsEntity(record.targetId()) && !hadEcsEntity(record.targetId())
                    && !isSuspended(record.targetId())) {
                errors.add("evolutionHistory targetId is neither active nor archived: " + record.targetId());
            }
            for (Identifier consumedId : record.consumedIds()) {
                if (!unwoundArchive.containsKey(consumedId)) {
                    errors.add("evolutionHistory consumedId missing from unwoundArchive: " + consumedId + " -> "
                            + record.targetId());
                }
            }
        }
        // 5. AddEcsEntitiesComponent.Data.addedChildren tracking
        for (EcsEntityInstance parent : ecsEntities.values()) {
            EcsComponentInstance<?> comp = parent.getComponentHolder()
                    .getComponent(AddEcsEntitiesComponent.getIdentifier());
            if (comp != null && comp.getData() instanceof AddEcsEntitiesComponent.Data addData) {
                for (Identifier childId : addData.getAddedChildren()) {
                    if (!hasEcsEntity(childId) && !hadEcsEntity(childId) && !isSuspended(childId)) {
                        errors.add(
                                "Parent " + parent.getEcsEntityId() + " tracks missing/unarchived child: " + childId);
                    }
                }
            }
        }
        // 6. Temporary revocation guard must be empty outside active revocation
        if (!revokingEntities.isEmpty()) {
            errors.add("Stale entries in revokingEntities: " + revokingEntities);
        }
        return errors;
    }
}
