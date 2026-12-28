package net.zic.ascension.api.ascension.core.ecs_entity;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.rpg_engine.source.data_source.DataSourceInstance;
import net.zic.zenithlib.network.ByteBufHelpers;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.ArrayList;

public class EcsEntityHolder implements DataSourceInstance<EcsEntityDataSource> {
    private final Map<Identifier, EcsEntityInstance> ecsEntities = new HashMap<>();
    // nullable hahaha T-T
    /**
     * Okay, wtf are this fields, and why do we need it?
     * Okay, so we can evolve EcsEntities, right? Right. But, this changes their
     * identifier, because we're fundamentally changing the underlying entity.
     * Now, this would be okay, but remember, we need to wind back time on save
     * (i.e. undo all the effects an EcsEntity has on the LivingEntity it's attached
     * to).
     *
     * Now, say we have an technique EcsEntity which adds a skill EcsEntity, which
     * then evolves (and thus has a different Identifier). Now, when we try to wind
     * back time, we *might* remove the technique **before** we unevolve the skill.
     *
     * But then, the technique doesn't remove the skill, and we're left with a skill
     * still at the end, and we have failed to correctly unwind the state.
     */
    protected final List<EcsEntityInstance> loadedOrder = new ArrayList<>();
    private final Map<EcsEntityInstance, Integer> invarientIndices = new HashMap<>();
    private final Map<Integer, EcsEntityInstance> reverseInvarientIndices = new HashMap<>();
    private Integer counter = 1;

    // sync state, only the dirty and removed ecsEntities are sent in a partial
    // patch
    private final Set<Identifier> dirtyEcsEntities = new HashSet<>();
    private final Set<Identifier> removedEcsEntities = new HashSet<>();

    private void addInvarientIndex(EcsEntityInstance instance) {
        invarientIndices.put(instance, counter);
        reverseInvarientIndices.put(counter, instance);
        counter++;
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

        previous.forEach(instance -> {
            Integer index = invarientIndices.get(getEcsEntity(instance));

            reverseInvarientIndices.put(index, replacement);
            removeEcsEntityFinal(instance);
        });

        loadedOrder.add(replacement);
        ecsEntities.put(replacement.getEcsEntityId(), replacement);
        addInvarientIndex(replacement);

        return true;
    }

    public boolean addEcsEntity(EcsEntityInstance instance) {
        if (instance == null || hasEcsEntity(instance.getEcsEntityId())) {
            return false;
        }

        Identifier ecsEntity = instance.getEcsEntityId();
        loadedOrder.add(instance);
        ecsEntities.put(ecsEntity, instance);
        addInvarientIndex(instance);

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
        if (!hasEcsEntity(ecsEntity)) {
            return false;
        }

        loadedOrder.remove(getEcsEntity(ecsEntity));
        invarientIndices.remove(getEcsEntity(ecsEntity));
        dirtyEcsEntities.remove(ecsEntity);
        removedEcsEntities.add(ecsEntity);
        ecsEntities.remove(ecsEntity);
        return true;
    }

    public boolean hasEcsEntity(Identifier ecsEntity) {
        return ecsEntities.containsKey(ecsEntity);
    }

    public @Nullable EcsEntityInstance getEcsEntity(Identifier ecsEntity) {
        return ecsEntities.get(ecsEntity);
    }

    public Integer getInvarientIndex(Identifier ecsEntity) {
        return invarientIndices.get(getEcsEntity(ecsEntity));
    }

    public Integer getInvarientIndex(EcsEntityInstance ecsEntity) {
        return invarientIndices.get(ecsEntity);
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

    // should be used if you changed a ecsEntities EcsEntityData
    public void markEcsEntityDirty(Identifier ecsEntity) {
        if (hasEcsEntity(ecsEntity)) {
            dirtyEcsEntities.add(ecsEntity);
        }
    }

    // ──Raw Manipulation────────────────────────────────────────────────────────

    /**
     * Might not be what you want!
     *
     * If you want to update and replace it, you're using the right method!
     *
     * If you want to remove an EcsEntity *and* call it's cleanup code, use
     * {@code AscensionOriginSourceHelper}.
     *
     * If you *really* want to remove an EcsEntity *without* calling it's cleanup
     * code, and *you know nothing else holds it's invarient index*, you *may* call
     * {@link removeEcsEntityFinal}.
     *
     * But, *it is recommended that you modify EcsEntityInstances in place*, so that
     * *if an EcsEntity added them, it will know how to remove them*
     */
    public @Nullable EcsEntityInstance rawRemoveEcsEntity(Identifier ecsEntity) {
        loadedOrder.remove(getEcsEntity(ecsEntity));
        return ecsEntities.remove(ecsEntity);
    }

    public void rawAddEcsEntity(EcsEntityInstance instance) {
        loadedOrder.add(instance);
        ecsEntities.put(instance.getEcsEntityId(), instance);
    }

    public void addEcsEntity(EcsEntityInstance instance, Integer index) {
        ecsEntities.put(instance.getEcsEntityId(), instance);
        invarientIndices.put(instance, index);
        reverseInvarientIndices.put(index, instance);
    }

    // ──Sync────────────────────────────────────────────────────────

    void encodeFull(ByteBuf buf, RegistryAccess access) {
        buf.writeInt(ecsEntities.size());
        for (EcsEntityInstance instance : loadedOrder) {
            instance.encodeFull(buf, access);
        }
        clearSyncState();
    }

    void encodePartial(ByteBuf buf, RegistryAccess access) {
        buf.writeInt(dirtyEcsEntities.size());
        for (Identifier ecsEntity : dirtyEcsEntities) {
            ecsEntities.get(ecsEntity).encodePartial(buf, access);
        }
        ByteBufHelpers.encodeCollection(removedEcsEntities, buf, ByteBufHelpers::encodeIdentifier);
        clearSyncState();
    }

    void decodeFull(ByteBuf buf, RegistryAccess access) {
        ecsEntities.clear();
        decodeInstances(buf, access);
        clearSyncState();
    }

    void decodePartial(ByteBuf buf, RegistryAccess access) {
        decodeInstances(buf, access);
        ByteBufHelpers.decodeArray(buf, ByteBufHelpers::decodeIdentifier).forEach(ecsEntities::remove);
        clearSyncState();
    }

    private void decodeInstances(ByteBuf buf, RegistryAccess access) {
        int size = buf.readInt();
        for (int i = 0; i < size; i++) {
            EcsEntityInstance instance = EcsEntityInstance.decodePartial(buf, access);
            if (instance != null) {
                loadedOrder.add(instance);
                ecsEntities.put(instance.getEcsEntityId(), instance);
                addInvarientIndex(instance);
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
