package net.zic.ascension.api.ascension.core.ecs_entity;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.component.EcsComponentHolder;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.zic.ascension.impl.core.system.RequirementSystem;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.impl.core.system.AscensionSystems;
import net.zic.zenithlib.nbt.NbtHelpers;
import net.zic.zenithlib.network.ByteBufHelpers;
import org.jspecify.annotations.Nullable;
import net.zic.ascension.AscensionCraft;

import java.util.Map;
import java.util.function.Consumer;

/**
 * A ecsEntity held by an origin source.
 * Wraps a EcsEntity and its data, and defers calls to the ecsEntity so it
 * always receives its own typed data.
 */
public final class EcsEntityInstance {
    private final Identifier ecsEntityId;
    private final EcsEntity ecsEntity;
    private final EcsComponentHolder componentHolder;

    private int invariantIndex = -1;

    int getInvariantIndex() {
        return invariantIndex;
    }

    void setInvariantIndex(int invariantIndex) {
        this.invariantIndex = invariantIndex;
    }

    EcsEntityInstance(Identifier ecsEntityId, EcsEntity ecsEntity, EcsComponentHolder componentHolder) {
        this.ecsEntityId = ecsEntityId;
        this.ecsEntity = ecsEntity;
        this.componentHolder = componentHolder;
    }

    // creates an instance with fresh data
    public static EcsEntityInstance create(Identifier ecsEntityId, EcsEntity ecsEntity,
            RegistryAccess access) {
        EcsComponentHolder componentHolder = new EcsComponentHolder();
        ecsEntity.getComponents().forEach(component -> componentHolder
                .addComponent(
                        EcsComponentInstance.create(component.identifier(), component, access)));
        return new EcsEntityInstance(ecsEntityId, ecsEntity, componentHolder);
    }

    // creates a fresh instance by looking up the ecsEntity, null if it does not
    // exist
    public static @Nullable EcsEntityInstance create(Identifier ecsEntityId, RegistryAccess access) {
        var ecsEntityRef = EcsRegistries.ECS_ENTITY_REGISTRY.get(ecsEntityId);
        if (ecsEntityRef.isEmpty()) {
            return null;
        }
        var ecsEntity = ecsEntityRef.get().value();

        return ecsEntity == null ? null : create(ecsEntityId, ecsEntity, access);
    }

    // ──Getters────────────────────────────────────────────────────────
    public Identifier getEcsEntityId() {
        return ecsEntityId;
    }

    public EcsEntity getEcsEntity() {
        return ecsEntity;
    }

    public EcsComponentHolder getComponentHolder() {
        return componentHolder;
    }

    // ──Dispatch────────────────────────────────────────────────────────

    public void onAdded(OriginSource source) {
        AscensionSystems.OnAddedSystems.BASE_ON_ADDED_SYSTEM.onAdded(source, this);
    }

    public void onRemoved(OriginSource source) {
        AscensionSystems.OnAddedSystems.BASE_ON_ADDED_SYSTEM.onRemoved(source, this);
    }

    public void applyToEntity(LivingEntity entity) {
        removeFromEntity(entity);
        // TODO: system for this
    }

    public void removeFromEntity(LivingEntity entity) {
    }

    public void recheck(OriginSource source) {
        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder != null && holder.isSuspended(this.ecsEntityId)) {
            RequirementSystem.INSTANCE.check(source, this);
            return;
        }
        for (PredicateSystem system : PredicateSystem.PREDICATE_SYSTEMS) {
            system.check(source, this);
        }
    }

    // ──Serialization────────────────────────────────────────────────────────

    public void write(ValueOutput output, RegistryAccess access) {
        NbtHelpers.writeIdentifier(output, "id", ecsEntityId);
        componentHolder.write(output, access);
    }

    // loads a saved instance, returns null if the ecsEntity no longer exists
    public static @Nullable EcsEntityInstance read(ValueInput input, RegistryAccess access) {
        Identifier ecsEntityId = NbtHelpers.readIdentifier(input, "id");
        if (ecsEntityId == null) {
            return null;
        }
        var ecsEntityRef = EcsRegistries.ECS_ENTITY_REGISTRY.get(ecsEntityId);
        if (ecsEntityRef.isEmpty()) {
            return null;
        }
        var ecsEntity = ecsEntityRef.get().value();
        if (ecsEntity == null) {
            return null;
        }

        EcsEntityInstance instance = EcsEntityInstance.create(ecsEntityId, ecsEntity, access);
        instance.componentHolder.read(input, access);
        return instance;
    }
    // ──Sync────────────────────────────────────────────────────────

    // the data is length prefixed so a ecsEntity the client does not know can be
    // skipped
    public void encodeFull(ByteBuf buf, RegistryAccess access) {
        ByteBufHelpers.encodeIdentifier(ecsEntityId, buf);
        ByteBuf dataBuf = Unpooled.buffer();
        try {
            componentHolder.encodeFull(dataBuf, access);
            buf.writeInt(dataBuf.readableBytes());
            buf.writeBytes(dataBuf);
        } finally {
            dataBuf.release();
        }
    }

    // the data is length prefixed so a ecsEntity the client does not know can be
    // skipped
    public void encodePartial(ByteBuf buf, RegistryAccess access) {
        ByteBufHelpers.encodeIdentifier(ecsEntityId, buf);
        ByteBuf dataBuf = Unpooled.buffer();
        try {
            componentHolder.encodePartial(dataBuf, access);
            buf.writeInt(dataBuf.readableBytes());
            buf.writeBytes(dataBuf);
        } finally {
            dataBuf.release();
        }
    }

    // decodes an instance, returns null if the ecsEntity does not exist on this
    // side
    public static @Nullable EcsEntityInstance decodeFull(ByteBuf buf, RegistryAccess access) {
        Identifier ecsEntityId = ByteBufHelpers.decodeIdentifier(buf);
        int length = buf.readInt();
        ByteBuf dataBuf = buf.readSlice(length);
        var ecsEntityRef = EcsRegistries.ECS_ENTITY_REGISTRY.get(ecsEntityId);
        if (ecsEntityRef.isEmpty()) {
            return null;
        }
        var ecsEntity = ecsEntityRef.get().value();

        if (ecsEntity == null)
            return null;

        EcsEntityInstance ecsEntityInstance = EcsEntityInstance.create(ecsEntityId, ecsEntity, access);
        ecsEntityInstance.componentHolder.decodeFull(dataBuf, access);
        return ecsEntityInstance;
    }

    // decodes an instance, returns null if the ecsEntity does not exist on this
    // side
    public static void decodePartialInto(
            ByteBuf buf,
            RegistryAccess access,
            Map<Identifier, EcsEntityInstance> existingMap,
            Consumer<EcsEntityInstance> onNewInstance) {
        Identifier ecsEntityId = ByteBufHelpers.decodeIdentifier(buf);
        int length = buf.readInt();
        ByteBuf dataBuf = buf.readSlice(length);

        EcsEntityInstance existing = existingMap.get(ecsEntityId);
        if (existing != null) {
            existing.componentHolder.decodePartial(dataBuf, access);
            return;
        }

        var ecsEntityRef = EcsRegistries.ECS_ENTITY_REGISTRY.get(ecsEntityId);
        if (ecsEntityRef.isEmpty() || ecsEntityRef.get().value() == null) {
            return;
        }

        EcsEntityInstance created = EcsEntityInstance.create(ecsEntityId, ecsEntityRef.get().value(), access);
        created.componentHolder.decodePartial(dataBuf, access);
        onNewInstance.accept(created);
    }
}
