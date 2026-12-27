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

public class EcsEntityHolder implements DataSourceInstance<EcsEntityDataSource> {
    private final Map<Identifier, EcsEntityInstance> ecsEntities = new HashMap<>();

    // sync state, only the dirty and removed ecsEntities are sent in a partial
    // patch
    private final Set<Identifier> dirtyEcsEntities = new HashSet<>();
    private final Set<Identifier> removedEcsEntities = new HashSet<>();

    public boolean addEcsEntity(EcsEntityInstance instance) {
        if (instance == null || hasEcsEntity(instance.getEcsEntityId())) {
            return false;
        }
        Identifier ecsEntity = instance.getEcsEntityId();
        ecsEntities.put(ecsEntity, instance);
        removedEcsEntities.remove(ecsEntity);
        dirtyEcsEntities.add(ecsEntity);
        return true;
    }

    public boolean replaceEcsEntities(Set<Identifier> previous, EcsEntityInstance replacement) {
        if (replacement == null || previous.isEmpty() || hasEcsEntity(replacement.getEcsEntityId())
                || !ecsEntities.keySet().containsAll(previous)) {
            return false;
        }
        previous.forEach(this::removeEcsEntity);
        return addEcsEntity(replacement);
    }

    public boolean removeEcsEntity(Identifier ecsEntity) {
        if (!hasEcsEntity(ecsEntity)) {
            return false;
        }
        ecsEntities.remove(ecsEntity);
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
    public Map<Identifier, EcsEntityInstance> getEcsEntitySnapshot() {
        return Map.copyOf(ecsEntities);
    }

    // restores ecsEntities without running any ecsEntity logic
    public void restore(Map<Identifier, EcsEntityInstance> rawEcsEntities) {
        ecsEntities.clear();
        ecsEntities.putAll(rawEcsEntities);
        dirtyEcsEntities.addAll(rawEcsEntities.keySet());
    }

    public void clearContainer() {
        ecsEntities.clear();
        dirtyEcsEntities.clear();
        removedEcsEntities.clear();
    }

    // ──Sync────────────────────────────────────────────────────────

    void encodeFull(ByteBuf buf, RegistryAccess access) {
        buf.writeInt(ecsEntities.size());
        for (EcsEntityInstance instance : ecsEntities.values()) {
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
            if (instance != null)
                ecsEntities.put(instance.getEcsEntityId(), instance);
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
