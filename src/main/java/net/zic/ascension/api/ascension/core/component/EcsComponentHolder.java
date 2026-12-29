package net.zic.ascension.api.ascension.core.component;

import io.netty.buffer.ByteBuf;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import net.zic.zenithlib.network.ByteBufHelpers;
import net.zic.zenithlib.nbt.NbtHelpers;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.HashMap;
import java.util.Set;

public class EcsComponentHolder {
    public static final SyncHandler<EcsComponentHolder> FULL_PATCH_SYNC_HANDLER = new EcsComponentSyncHandlers.FullPatchSyncHandler();
    public static final SyncHandler<EcsComponentHolder> PARTIAL_PATCH_SYNC_HANDLER = new EcsComponentSyncHandlers.PartialPatchSyncHandler();

    private final Map<Identifier, EcsComponentInstance<?>> components = new HashMap<Identifier, EcsComponentInstance<?>>();

    // sync state, only the dirty and removed components are sent in a partial patch
    private final Set<Identifier> dirtyComponents = new HashSet<Identifier>();
    private final Set<Identifier> removedComponents = new HashSet<Identifier>();

    public boolean addComponent(EcsComponentInstance<?> instance) {
        if (instance == null || hasComponent(instance.getComponentId())) {
            return false;
        }
        Identifier component = instance.getComponentId();
        components.put(component, instance);
        removedComponents.remove(component);
        dirtyComponents.add(component);
        return true;
    }

    public boolean replaceComponents(Set<Identifier> previous, EcsComponentInstance<?> replacement) {
        if (replacement == null || previous.isEmpty() || hasComponent(replacement.getComponentId())
                || !components.keySet().containsAll(previous)) {
            return false;
        }
        previous.forEach(this::removeComponent);
        return addComponent(replacement);
    }

    public boolean removeComponent(Identifier component) {
        if (!hasComponent(component)) {
            return false;
        }
        components.remove(component);
        dirtyComponents.remove(component);
        removedComponents.add(component);
        return true;
    }

    public boolean hasComponent(Identifier component) {
        return components.containsKey(component);
    }

    public @Nullable EcsComponentInstance<?> getComponent(Identifier component) {
        return components.get(component);
    }

    public Collection<Identifier> getComponents() {
        return components.keySet();
    }

    public Collection<EcsComponentInstance<?>> getComponentInstances() {
        return components.values();
    }

    // should be used if you changed a components ComponentData
    public void markComponentDirty(Identifier component) {
        if (hasComponent(component)) {
            dirtyComponents.add(component);
        }
    }

    // ──Raw Manipulation────────────────────────────────────────────────────────
    public Map<Identifier, EcsComponentInstance<?>> getComponentSnapshot() {
        return Map.copyOf(components);
    }

    // restores components without running any component logic
    public void restore(Map<Identifier, EcsComponentInstance<?>> rawComponents) {
        for (Identifier oldId : components.keySet()) {
            if (!rawComponents.containsKey(oldId)) {
                dirtyComponents.remove(oldId);
                removedComponents.add(oldId);
            }
        }
        components.clear();
        components.putAll(rawComponents);
        removedComponents.removeAll(rawComponents.keySet());
        dirtyComponents.addAll(rawComponents.keySet());
    }

    // overlays saved component instances onto this holder without removing new base
    // components
    public void overlayComponents(Map<Identifier, EcsComponentInstance<?>> savedComponents) {
        for (Map.Entry<Identifier, EcsComponentInstance<?>> entry : savedComponents.entrySet()) {
            Identifier compId = entry.getKey();
            components.put(compId, entry.getValue());
            removedComponents.remove(compId);
            dirtyComponents.add(compId);
        }
    }

    public void clearContainer() {
        components.clear();
        dirtyComponents.clear();
        removedComponents.clear();
    }

    // ──Serialization────────────────────────────────────────────────────────

    public void write(ValueOutput output, RegistryAccess access) {
        ValueOutput.ValueOutputList componentsList = output.childrenList("components");
        for (EcsComponentInstance<?> compInstance : components.values()) {
            compInstance.write(componentsList.addChild(), access);
        }
    }

    public void read(ValueInput input, RegistryAccess access) {
        Optional<ValueInput.ValueInputList> listOpt = input.childrenList("components");
        if (listOpt.isEmpty()) {
            return;
        }

        for (ValueInput entryInput : listOpt.get()) {
            Identifier componentId = NbtHelpers.readIdentifier(entryInput, "id");
            EcsComponentInstance<?> existing = componentId != null ? this.components.get(componentId) : null;

            EcsComponentInstance<?> decoded = EcsComponentInstance.read(entryInput, access, existing);
            if (decoded != null) {
                this.components.put(decoded.getComponentId(), decoded);
            }
        }
    }

    // ──Sync────────────────────────────────────────────────────────

    public void encodeFull(ByteBuf buf, RegistryAccess access) {
        buf.writeInt(components.size());
        for (EcsComponentInstance<?> instance : components.values()) {
            instance.encode(buf, access);
        }
        clearSyncState();
    }

    public void encodePartial(ByteBuf buf, RegistryAccess access) {
        buf.writeInt(dirtyComponents.size());
        for (Identifier component : dirtyComponents) {
            EcsComponentInstance<?> instance = components.get(component);
            if (instance != null) {
                instance.encode(buf, access);
            }
        }
        ByteBufHelpers.encodeCollection(removedComponents, buf, ByteBufHelpers::encodeIdentifier);
        clearSyncState();
    }

    public void decodeFull(ByteBuf buf, RegistryAccess access) {
        Map<Identifier, EcsComponentInstance<?>> previous = new HashMap<>(components);
        components.clear();
        decodeInstances(buf, access, previous);
        clearSyncState();
    }

    private void decodeInstances(
            ByteBuf buf,
            RegistryAccess access,
            Map<Identifier, EcsComponentInstance<?>> existingLookup) {
        int size = buf.readInt();
        for (int i = 0; i < size; i++) {
            EcsComponentInstance<?> instance = EcsComponentInstance.decode(buf, access, existingLookup);
            if (instance != null) {
                components.put(instance.getComponentId(), instance);
            }
        }
    }

    public void decodePartial(ByteBuf buf, RegistryAccess access) {
        decodeInstances(buf, access, components);
        ByteBufHelpers.decodeArray(buf, ByteBufHelpers::decodeIdentifier).forEach(components::remove);
        clearSyncState();
    }

    void clearSyncState() {
        dirtyComponents.clear();
        removedComponents.clear();
    }

    public SyncHandler<EcsComponentHolder> syncHandler(boolean fullPatch) {
        return fullPatch ? FULL_PATCH_SYNC_HANDLER : PARTIAL_PATCH_SYNC_HANDLER;
    }
}
