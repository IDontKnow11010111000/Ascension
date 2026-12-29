package net.zic.ascension.api.ascension.core.component;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.zic.ascension.api.ascension.core.CoreRegistries;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.zenithlib.nbt.NbtHelpers;
import net.zic.zenithlib.network.ByteBufHelpers;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.Map;

/**
 * A component held by an origin source.
 * Wraps a Component and its data.
 */
public final class EcsComponentInstance<D extends EcsComponentData> {
    private final EcsComponent<D> component;
    private final D data;
    private final Identifier componentId;

    EcsComponentInstance(EcsComponent<D> component, D data, Identifier componentId) {
        this.component = component;
        this.data = data;
        this.componentId = componentId;
    }

    public Identifier getComponentId() {
        return componentId;
    }

    // creates an instance with fresh data
    public static <D extends EcsComponentData> EcsComponentInstance<D> create(Identifier componentId,
            EcsComponent<D> component,
            RegistryAccess access) {
        return new EcsComponentInstance<>(component, component.newData(access), componentId);
    }

    // creates a fresh instance by looking up the component, null if it does not
    // exist
    public static @Nullable EcsComponentInstance<?> create(Identifier componentId, RegistryAccess access) {
        var componentRef = EcsRegistries.COMPONENT_REGISTRY.get(componentId);
        if (componentRef.isEmpty()) {
            return null;
        }
        var component = componentRef.get().value();

        return component == null ? null : create(componentId, component, access);
    }

    // ──Getters────────────────────────────────────────────────────────
    public EcsComponent<D> getComponent() {
        return component;
    }

    public D getData() {
        return data;
    }

    /**
     * narrows this instance to a concrete component class, e.g.
     * {@code instance.as(SimpleComponent.class)}.
     * the data is always created by the component, so it always matches the
     * component's data type
     * 
     * @return this instance typed to the component, or null if the component is not
     *         of that class
     */
    @SuppressWarnings("unchecked")
    public <E extends EcsComponentData, T extends EcsComponent<E>> @Nullable EcsComponentInstance<E> as(
            Class<T> componentClass) {
        return componentClass.isInstance(component) ? (EcsComponentInstance<E>) this : null;
    }

    /**
     * narrows this instance to a concrete component and returns the component
     *
     * @return this instance typed to the component, or null if the component is not
     *         of that class
     */
    @SuppressWarnings("unchecked")
    public <E extends EcsComponentData, T extends EcsComponent<E>> @Nullable T asComponent(
            Class<T> componentClass) {
        return componentClass.isInstance(component) ? (T) this.component : null;
    }

    /**
     * narrows this instance to a concrete component and returns it's data
     *
     * @return this instance typed to the component, or null if the component is not
     *         of that class
     */
    @SuppressWarnings("unchecked")
    public <E extends EcsComponentData, T extends EcsComponent<E>> @Nullable E asComponentData(
            Class<T> componentClass) {
        return componentClass.isInstance(component) ? (E) this.data : null;
    }

    // ──Dispatch────────────────────────────────────────────────────────

    public void onAdded(OriginSource source) {
    }

    public void onRemoved(OriginSource source) {
    }

    public void applyToEntity(LivingEntity entity) {
    }

    public void removeFromEntity(LivingEntity entity) {
    }

    // ──Serialization────────────────────────────────────────────────────────

    public void write(ValueOutput output, RegistryAccess access) {
        NbtHelpers.writeIdentifier(output, "id", getComponentId());
        component.serializerHandler().write(data, output.child("data"), access);
    }

    // loads a saved instance, returns null if the component no longer exists
    public static @Nullable EcsComponentInstance<?> read(ValueInput input, RegistryAccess access) {
        return read(input, access, null);
    }

    public static @Nullable EcsComponentInstance<?> read(
            ValueInput input,
            RegistryAccess access,
            @Nullable EcsComponentInstance<?> existing) {
        Identifier componentId = NbtHelpers.readIdentifier(input, "id");
        if (componentId == null) {
            return null;
        }

        if (existing != null && existing.getComponentId().equals(componentId)) {
            return readTyped(input, componentId, existing.getComponent(), access);
        }

        var componentRef = EcsRegistries.COMPONENT_REGISTRY.get(componentId);
        if (componentRef.isEmpty()) {
            return null;
        }
        var component = componentRef.get().value();
        if (component == null) {
            return null;
        }
        return readTyped(input, componentId, component, access);
    }

    private static <D extends EcsComponentData> EcsComponentInstance<D> readTyped(
            ValueInput input,
            Identifier componentId,
            EcsComponent<D> component,
            RegistryAccess access) {
        Optional<ValueInput> dataInput = input.child("data");
        D data = dataInput.map(child -> component.serializerHandler().read(child, access)).orElse(null);
        if (data == null) {
            data = component.newData(access);
        }
        return new EcsComponentInstance<>(component, data, componentId);
    }

    // ──Sync────────────────────────────────────────────────────────

    // the data is length prefixed so a component the client does not know can be
    // skipped
    public void encode(ByteBuf buf, RegistryAccess access) {
        ByteBufHelpers.encodeIdentifier(getComponentId(), buf);
        ByteBuf dataBuf = Unpooled.buffer();
        try {
            component.syncHandler().encode(data, dataBuf, access);
            buf.writeInt(dataBuf.readableBytes());
            buf.writeBytes(dataBuf);
        } finally {
            dataBuf.release();
        }
    }

    // decodes an instance, returns null if the component does not exist on this
    // side
    public static @Nullable EcsComponentInstance<?> decode(ByteBuf buf, RegistryAccess access) {
        return decode(buf, access, (EcsComponentInstance<?>) null);
    }

    public static @Nullable EcsComponentInstance<?> decode(
            ByteBuf buf,
            RegistryAccess access,
            Map<Identifier, EcsComponentInstance<?>> existingLookup) {
        Identifier componentId = ByteBufHelpers.decodeIdentifier(buf);
        int length = buf.readInt();
        ByteBuf dataBuf = buf.readSlice(length);

        EcsComponentInstance<?> existing = existingLookup.get(componentId);
        if (existing != null) {
            return decodeIntoExisting(dataBuf, existing, access);
        }

        var componentRef = EcsRegistries.COMPONENT_REGISTRY.get(componentId);
        if (componentRef.isEmpty()) {
            return null;
        }
        var component = componentRef.get().value();
        if (component == null) {
            return null;
        }
        return decodeTyped(dataBuf, componentId, component, access);
    }

    public static @Nullable EcsComponentInstance<?> decode(
            ByteBuf buf,
            RegistryAccess access,
            @Nullable EcsComponentInstance<?> existing) {
        Identifier componentId = ByteBufHelpers.decodeIdentifier(buf);
        int length = buf.readInt();
        ByteBuf dataBuf = buf.readSlice(length);

        if (existing != null && existing.getComponentId().equals(componentId)) {
            return decodeIntoExisting(dataBuf, existing, access);
        }

        var componentRef = EcsRegistries.COMPONENT_REGISTRY.get(componentId);
        if (componentRef.isEmpty()) {
            return null;
        }
        var component = componentRef.get().value();
        if (component == null) {
            return null;
        }
        return decodeTyped(dataBuf, componentId, component, access);
    }

    private static <D extends EcsComponentData> EcsComponentInstance<D> decodeIntoExisting(
            ByteBuf buf,
            EcsComponentInstance<D> existing,
            RegistryAccess access) {
        existing.getComponent().syncHandler().decode(existing.getData(), buf, access);
        return existing;
    }

    private static <D extends EcsComponentData> EcsComponentInstance<D> decodeTyped(
            ByteBuf buf,
            Identifier componentId,
            EcsComponent<D> component,
            RegistryAccess access) {
        D data = component.newData(access);
        component.syncHandler().decode(data, buf, access);
        return new EcsComponentInstance<>(component, data, componentId);
    }
}
