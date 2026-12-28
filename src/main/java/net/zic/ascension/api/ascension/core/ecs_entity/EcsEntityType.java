package net.zic.ascension.api.ascension.core.ecs_entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public interface EcsEntityType {
    Map<Identifier, MapCodec<? extends EcsEntityType>> TYPES = new HashMap<>();
    Map<MapCodec<? extends EcsEntityType>, Identifier> REVERSE_TYPES = new HashMap<>();

    static <T extends EcsEntityType> MapCodec<T> registerType(Identifier id, MapCodec<T> codec) {
        TYPES.put(id, codec);
        REVERSE_TYPES.put(codec, id);
        return codec;
    }

    Codec<MapCodec<? extends EcsEntityType>> TYPE_CODEC = Identifier.CODEC.comapFlatMap(
            id -> {
                MapCodec<? extends EcsEntityType> codec = TYPES.get(id);
                return codec != null
                        ? DataResult.success(codec)
                        : DataResult.error(() -> "Unknown EcsEntityType type: " + id);
            },
            codec -> REVERSE_TYPES.get(codec));

    MapCodec<EcsEntityType> DISPATCH_MAP_CODEC = TYPE_CODEC.dispatchMap(
            "type",
            EcsEntityType::codec,
            codec -> codec);

    Codec<EcsEntityType> CODEC = DISPATCH_MAP_CODEC.codec();

    public static <T extends EcsEntityType, D> DataResult<T> applyPatch(
            MapCodec<T> codec,
            DynamicOps<D> ops,
            T baseInstance,
            D patchInput) {
        return codec.encode(baseInstance, ops, ops.mapBuilder())
                .build(ops.emptyMap())
                .flatMap(encodedBase -> ops.getMap(encodedBase))
                .flatMap(baseMap -> ops.getMap(patchInput).flatMap(patchMap -> {
                    Map<D, D> merged = new HashMap<>();
                    baseMap.entries().forEach(pair -> merged.put(pair.getFirst(), pair.getSecond()));
                    patchMap.entries().forEach(pair -> merged.put(pair.getFirst(), pair.getSecond()));

                    return codec.decode(ops, MapLike.forMap(merged, ops));
                }));
    }

    MapCodec<? extends EcsEntityType> codec();

    @SuppressWarnings("unchecked")
    default <T extends EcsEntityType> Optional<T> as(Class<T> ecsEntityTypeClass) {
        if (ecsEntityTypeClass.isInstance(this)) {
            return Optional.of((T) this);
        }

        return Optional.empty();
    }
}
