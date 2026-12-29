package net.zic.ascension.api.ascension.core.ecs_entity;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.rpg_engine.source.data_source.DataSourceInstance;
import net.zic.zenithlib.network.ByteBufHelpers;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class EcsEntityHolder implements DataSourceInstance<EcsEntityDataSource> {
    private final Map<Identifier, EcsEntityInstance> ecsEntities = new HashMap<>();

    // Server-only event recheck tracking keyed by invariant index
    private final Map<Class<? extends OriginSourceEvent>, Set<Integer>> recheckMap = new HashMap<>();
    private final Map<Integer, Set<Class<? extends OriginSourceEvent>>> reverseRecheckMap = new HashMap<>();

    /**
     * Tracks load order and stable invariant indices for save unwinding across
     * entity evolutions.
     */
    protected final List<EcsEntityInstance> loadedOrder = new ArrayList<>();
    private final Map<EcsEntityInstance, Integer> invarientIndices = new HashMap<>();
    private final Map<Integer, EcsEntityInstance> reverseInvarientIndices = new HashMap<>();
    private final Map<Integer, Set<Integer>> aliasedIndices = new HashMap<>();
    private int counter = 1;

    // Sync state: only dirty and removed ecsEntities are sent in a partial patch
    private final Set<Identifier> dirtyEcsEntities = new HashSet<>();
    private final Set<Identifier> removedEcsEntities = new HashSet<>();

    // ──OriginSourceEvent
    // Dispatch─────────────────────────────────────────────────────────

    /**
     * Dispatches an exact-class event to all subscribed EcsEntityInstances.
     * Snapshots listener indices so callbacks may safely add, mutate, or remove
     * entities mid-event.
     */
    public <E extends OriginSourceEvent> void dispatchEvent(E event,
            BiConsumer<EcsEntityInstance, E> handler) {
        Set<Integer> indices = recheckMap.get(event.getClass());
        if (indices == null || indices.isEmpty()) {
            return;
        }

        for (int index : List.copyOf(indices)) {
            EcsEntityInstance instance = reverseInvarientIndices.get(index);
            if (instance != null && invarientIndices.containsKey(instance)) {
                handler.accept(instance, event);
            }
        }
    }

    /**
     * Dispatches an event to listeners registered for its exact class OR any
     * superclass/interface
     * (e.g., subscribing to LivingDamageOriginSourceEvent and receiving
     * LivingDamageOriginSourceEvent.Post).
     */
    public <E extends OriginSourceEvent> void dispatchEventHierarchy(E event,
            BiConsumer<EcsEntityInstance, E> handler) {
        if (recheckMap.isEmpty()) {
            return;
        }

        Class<?> eventClass = event.getClass();
        Set<Integer> matchedIndices = new LinkedHashSet<>();

        for (Map.Entry<Class<? extends OriginSourceEvent>, Set<Integer>> entry : recheckMap.entrySet()) {
            if (entry.getKey().isAssignableFrom(eventClass)) {
                matchedIndices.addAll(entry.getValue());
            }
        }

        for (int index : matchedIndices) {
            EcsEntityInstance instance = reverseInvarientIndices.get(index);
            if (instance != null && invarientIndices.containsKey(instance)) {
                handler.accept(instance, event);
            }
        }
    }

    /**
     * Returns a snapshot of EcsEntityInstances subscribed to the exact event class.
     */
    public List<EcsEntityInstance> getInstancesForOriginSourceEvent(Class<? extends OriginSourceEvent> eventClass) {
        Set<Integer> indices = recheckMap.get(eventClass);
        if (indices == null || indices.isEmpty()) {
            return Collections.emptyList();
        }

        List<EcsEntityInstance> result = new ArrayList<>(indices.size());
        for (int index : indices) {
            EcsEntityInstance instance = reverseInvarientIndices.get(index);
            if (instance != null) {
                result.add(instance);
            }
        }
        return result;
    }

    // ──Internal Index & Listener Registration────────────────────────────────

    private int assignInvariantIndex(EcsEntityInstance instance) {
        int index = counter++;
        invarientIndices.put(instance, index);
        reverseInvarientIndices.put(index, instance);
        return index;
    }

    private void registerRecheckOriginSourceEvents(int index, EcsEntityInstance instance) {
        Set<Class<? extends OriginSourceEvent>> reverseSet = new HashSet<>();
        instance.getComponentHolder().getComponentInstances().forEach(c -> {
            c.getComponent().recheckOn().forEach(event -> {
                recheckMap.computeIfAbsent(event, k -> new HashSet<>()).add(index);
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
                Set<Integer> listeners = recheckMap.get(event);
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

    /**
     * Please only use this for datafixups
     *
     * Because this clutters the datamaps... In a nessecery way, but it clutters
     * them nonetheless.
     *
     * Use MultiEvolutionComponent/-System for this purpose, or do what it does
     */
    public boolean replaceEcsEntities(Set<Identifier> previous, EcsEntityInstance replacement) {
        if (replacement == null || previous.isEmpty() || hasEcsEntity(replacement.getEcsEntityId())
                || !ecsEntities.keySet().containsAll(previous)) {
            return false;
        }

        List<Integer> oldIndices = new ArrayList<>(previous.size());
        for (Identifier prevId : previous) {
            Integer index = invarientIndices.get(getEcsEntity(prevId));
            removeEcsEntityFinal(prevId);
            if (index != null) {
                oldIndices.add(index);
            }
        }

        Identifier replacementId = replacement.getEcsEntityId();
        loadedOrder.add(replacement);
        ecsEntities.put(replacementId, replacement);

        int newIndex = assignInvariantIndex(replacement);
        registerRecheckOriginSourceEvents(newIndex, replacement);

        // Point all replaced invariant indices to the replacement and track them for
        // cleanup
        if (!oldIndices.isEmpty()) {
            Set<Integer> aliases = new HashSet<>(oldIndices);
            for (int oldIndex : oldIndices) {
                reverseInvarientIndices.put(oldIndex, replacement);
                Set<Integer> inherited = aliasedIndices.remove(oldIndex);
                if (inherited != null) {
                    aliases.addAll(inherited);
                    for (int inheritedIdx : inherited) {
                        reverseInvarientIndices.put(inheritedIdx, replacement);
                    }
                }
            }
            aliasedIndices.put(newIndex, aliases);
        }

        removedEcsEntities.remove(replacementId);
        dirtyEcsEntities.add(replacementId);
        return true;
    }

    public boolean addEcsEntity(EcsEntityInstance instance) {
        if (instance == null || hasEcsEntity(instance.getEcsEntityId())) {
            return false;
        }

        Identifier ecsEntity = instance.getEcsEntityId();
        loadedOrder.add(instance);
        ecsEntities.put(ecsEntity, instance);
        addInstance(instance);

        removedEcsEntities.remove(ecsEntity);
        dirtyEcsEntities.add(ecsEntity);
        return true;
    }

    /**
     * Only use if you **are sure you want to break the invarient index of the
     * ecsEntity**.
     *
     * If you don't understand what that is, *don't use this*.
     */
    public boolean removeEcsEntityFinal(Identifier ecsEntity) {
        EcsEntityInstance instance = ecsEntities.remove(ecsEntity);
        if (instance == null) {
            return false;
        }

        loadedOrder.remove(instance);

        Integer index = invarientIndices.remove(instance);
        if (index != null) {
            unregisterRecheckOriginSourceEvents(index);
            reverseInvarientIndices.remove(index);

            Set<Integer> aliases = aliasedIndices.remove(index);
            if (aliases != null) {
                for (int aliasIndex : aliases) {
                    reverseInvarientIndices.remove(aliasIndex);
                }
            }
        }

        dirtyEcsEntities.remove(ecsEntity);
        removedEcsEntities.add(ecsEntity);
        return true;
    }

    public boolean hasEcsEntity(Identifier ecsEntity) {
        return ecsEntities.containsKey(ecsEntity);
    }

    public @Nullable EcsEntityInstance getEcsEntity(Identifier ecsEntity) {
        return ecsEntities.get(ecsEntity);
    }

    public @Nullable Integer getInvarientIndex(Identifier ecsEntity) {
        EcsEntityInstance instance = getEcsEntity(ecsEntity);
        return instance != null ? invarientIndices.get(instance) : null;
    }

    public @Nullable Integer getInvarientIndex(EcsEntityInstance ecsEntity) {
        return invarientIndices.get(ecsEntity);
    }

    public @Nullable EcsEntityInstance getByInvarientIndex(int index) {
        return reverseInvarientIndices.get(index);
    }

    public Collection<Identifier> getEcsEntityIds() {
        return ecsEntities.keySet();
    }

    public Collection<EcsEntityInstance> getEcsEntities() {
        return ecsEntities.values();
    }

    public Collection<EcsEntityInstance> getEcsEntityInstances() {
        return ecsEntities.values();
    }

    // Should be used if you changed an ecsEntity's EcsEntityData
    public void markEcsEntityDirty(Identifier ecsEntity) {
        if (hasEcsEntity(ecsEntity)) {
            dirtyEcsEntities.add(ecsEntity);
        }
    }

    // ──Raw Manipulation────────────────────────────────────────────────────────

    /**
     * Mutates an ecsEntity in place while preserving its invariant index and
     * updating event listeners.
     */
    public boolean mutateEcsEntity(Identifier ecsEntity, Consumer<EcsEntityInstance> mutator) {
        EcsEntityInstance instance = ecsEntities.get(ecsEntity);
        if (instance == null) {
            return false;
        }

        Integer index = invarientIndices.get(instance);
        if (index != null) {
            unregisterRecheckOriginSourceEvents(index);
        }

        mutator.accept(instance);

        if (index != null) {
            registerRecheckOriginSourceEvents(index, instance);
        }

        Identifier newId = instance.getEcsEntityId();
        if (!ecsEntity.equals(newId)) {
            ecsEntities.remove(ecsEntity);
            dirtyEcsEntities.remove(ecsEntity);
            removedEcsEntities.add(ecsEntity);
            ecsEntities.put(newId, instance);
        }

        removedEcsEntities.remove(newId);
        dirtyEcsEntities.add(newId);
        return true;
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
        buf.writeInt(dirtyEcsEntities.size());
        for (Identifier ecsEntity : dirtyEcsEntities) {
            EcsEntityInstance instance = ecsEntities.get(ecsEntity);
            if (instance != null) {
                instance.encodePartial(buf, access);
            }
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
                    loadedOrder.add(instance);
                    ecsEntities.put(instance.getEcsEntityId(), instance);
                }
            } else {
                EcsEntityInstance.decodePartialInto(buf, access, ecsEntities, created -> {
                    loadedOrder.add(created);
                    ecsEntities.put(created.getEcsEntityId(), created);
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
}
