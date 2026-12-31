package net.zic.ascension.api.ascension.core;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.system.*;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.LinkedHashMap;

public final class SystemRegistry {
    public static final Map<Identifier, ItemSystem> ITEM_SYSTEMS = new LinkedHashMap<>();
    public static final Map<Identifier, RegistrationSystem> REGISTRATION_SYSTEMS = new LinkedHashMap<>();
    public static final Map<Identifier, ModelSystem> MODEL_SYSTEMS = new LinkedHashMap<>();
    public static final Map<Identifier, OnAddedSystem> ON_ADDED_SYSTEMS = new LinkedHashMap<>();

    private SystemRegistry() {
    }

    public static @Nullable <S extends EcsSystem> S safeAccess(Map<Identifier, S> store, Identifier id) {
        if (id == null || store == null) {
            return null;
        }
        return store.get(id);
    }

    public static <S extends EcsSystem> void register(Map<Identifier, S> store, Identifier id, S system) {
        store.put(id, system);
    }
}
