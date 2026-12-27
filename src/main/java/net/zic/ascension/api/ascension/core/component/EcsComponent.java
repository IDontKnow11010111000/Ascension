package net.zic.ascension.api.ascension.core.component;

import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.StreamCodec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;
import net.zic.ascension.api.ascension.core.component.EcsComponent;

import java.util.HashMap;
import java.util.Map;

/**
 * A component is the fundamental data unit that datapacks/other mods build
 * (almost) everything out of (eventually)
 */
public interface EcsComponent<D extends EcsComponentData> {
    Map<Identifier, MapCodec<? extends EcsComponent<?>>> TYPES = new HashMap<>();
    Map<MapCodec<? extends EcsComponent<?>>, Identifier> REVERSE_TYPES = new HashMap<>();

    Codec<MapCodec<? extends EcsComponent<?>>> TYPE_CODEC = Identifier.CODEC.comapFlatMap(
            id -> {
                MapCodec<? extends EcsComponent<?>> codec = TYPES.get(id);
                return codec != null
                        ? DataResult.success(codec)
                        : DataResult.error(() -> "Unknown EcsComponent<?> type: " + id);
            },
            codec -> REVERSE_TYPES.get(codec));

    static MapCodec<EcsComponent<?>> DISPATCH_MAP_CODEC = TYPE_CODEC.dispatchMap(
            "type",
            EcsComponent<?>::codec,
            codec -> codec);

    Codec<EcsComponent<?>> CODEC = DISPATCH_MAP_CODEC.codec();

    // ──Data────────────────────────────────────────────────────────

    // creates fresh data, also used as the target when decoding
    D newData(RegistryAccess access);

    // saves and loads the data, read is expected to return new data
    SerializerHandler<D> serializerHandler();

    /**
     * syncs the data to clients. decode writes into existing data, so always call
     * {@link #newData} first and decode into that.
     * <p>
     * Do not use {@link SyncHandler.StreamCodecSyncHandler}, its decode does
     * nothing.
     */
    SyncHandler<D> syncHandler();

    static <T extends EcsComponent<?>> MapCodec<T> registerType(Identifier id, MapCodec<T> codec) {
        TYPES.put(id, codec);
        REVERSE_TYPES.put(codec, id);
        return codec;
    }

    MapCodec<? extends EcsComponent<?>> codec();

    default StreamCodec<RegistryFriendlyByteBuf, ? extends EcsComponent<?>> streamCodec() {
        return ByteBufCodecs.fromCodec(this.codec().codec()).cast();
    }

    Identifier identifier();
}
