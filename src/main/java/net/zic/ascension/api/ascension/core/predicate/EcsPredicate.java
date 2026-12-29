package net.zic.ascension.api.ascension.core.predicate;

import net.minecraft.network.RegistryFriendlyByteBuf;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.StreamCodec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Collection;
import java.util.Set;

/**
 * A predicate which can return true or false when evaluated. It *must* be used
 * together with a list of events that cause it's conditions to change...
 * Or, I'll just make a function which recursivly computes that :shrug:
 */
public interface EcsPredicate {
    Map<Identifier, MapCodec<? extends EcsPredicate>> TYPES = new HashMap<>();
    Map<MapCodec<? extends EcsPredicate>, Identifier> REVERSE_TYPES = new HashMap<>();

    Codec<MapCodec<? extends EcsPredicate>> TYPE_CODEC = Identifier.CODEC.comapFlatMap(
            id -> {
                MapCodec<? extends EcsPredicate> codec = TYPES.get(id);
                return codec != null
                        ? DataResult.success(codec)
                        : DataResult.error(() -> "Unknown EcsPredicate type: " + id);
            },
            codec -> REVERSE_TYPES.get(codec));

    static MapCodec<EcsPredicate> DISPATCH_MAP_CODEC = TYPE_CODEC.dispatchMap(
            "type",
            EcsPredicate::codec,
            codec -> codec);

    static <T extends EcsPredicate> MapCodec<T> registerType(Identifier id, MapCodec<T> codec) {
        TYPES.put(id, codec);
        REVERSE_TYPES.put(codec, id);
        return codec;
    }

    Codec<EcsPredicate> CODEC = DISPATCH_MAP_CODEC.codec();

    MapCodec<? extends EcsPredicate> codec();

    default StreamCodec<RegistryFriendlyByteBuf, ? extends EcsPredicate> streamCodec() {
        return ByteBufCodecs.fromCodec(this.codec().codec()).cast();
    }

    Identifier identifier();

    Boolean check(OriginSource source, EcsEntityInstance self);

    default Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return Set.of();
    }
}
