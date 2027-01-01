package net.zic.ascension.client.color.item;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.common.data_components.OriginSourceItemData;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

final class ItemTintOriginResolver {
    private static final int MAX_CACHE_ENTRIES = 256;

    private static final Map<OriginSourceItemData, OriginSource> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<OriginSourceItemData, OriginSource> eldest) {
                    return size() > MAX_CACHE_ENTRIES;
                }
            });

    private ItemTintOriginResolver() {
    }

    static @Nullable OriginSource resolve(
            ItemStack stack,
            @Nullable ClientLevel level,
            @Nullable LivingEntity entity) {
        OriginSourceItemData itemData = stack.get(OriginSourceItemData.TYPE.get());
        if (itemData != null && !itemData.isEmpty()) {
            HolderLookup.Provider registries = level != null
                    ? level.registryAccess()
                    : (entity != null ? entity.registryAccess() : null);
            if (registries != null) {
                OriginSource cached = CACHE.get(itemData);
                if (cached != null) {
                    return cached;
                }
                OriginSource materialized = itemData.toOriginSource(registries);
                CACHE.put(itemData, materialized);
                return materialized;
            }
        }
        return entity != null ? AscensionOriginSourceHelper.getEntitySource(entity) : null;
    }
}
