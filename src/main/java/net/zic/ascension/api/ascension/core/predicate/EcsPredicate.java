package net.zic.ascension.api.ascension.core.predicate;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public interface EcsPredicate {

    Map<Identifier, MapCodec<? extends EcsPredicate>> PREDICATE_TYPES = new HashMap<>();

    Codec<MapCodec<? extends EcsPredicate>> TYPE_CODEC = Identifier.CODEC.comapFlatMap(
            id -> {
                MapCodec<? extends EcsPredicate> codec = PREDICATE_TYPES.get(id);
                return codec != null
                        ? DataResult.success(codec)
                        : DataResult.error(() -> "Unknown EcsPredicate type: " + id);
            },
            codec -> PREDICATE_TYPES.entrySet().stream()
                    .filter(entry -> entry.getValue() == codec)
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Unregistered EcsPredicate MapCodec: " + codec)));

    /**
     * Inline predicate definition dispatched by {@code "type"}.
     */
    Codec<EcsPredicate> INLINE_CODEC = TYPE_CODEC.dispatch("type", EcsPredicate::codec, Function.identity());

    /**
     * Reference to a registered standalone predicate JSON ({@code {"id":
     * "<ns>:predicate/<path>"}}).
     */
    Codec<EcsPredicate> ID_OBJECT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("id").forGetter(pred -> {
                Identifier key = EcsRegistries.getPredicateKey(pred);
                if (key == null) {
                    throw new IllegalStateException(
                            "Cannot serialize unregistered EcsPredicate by id: " + pred.identifier());
                }
                return key;
            })).apply(instance, id -> {
                EcsPredicate resolved = EcsRegistries.getPredicate(id);
                if (resolved == null) {
                    throw new IllegalStateException("Unknown EcsPredicate id: " + id);
                }
                return resolved;
            }));

    /**
     * Accepts either a standalone predicate reference ({@code {"id":
     * "<ns>:predicate/..."}})
     * or an inline predicate definition ({@code {"type": "..."}}).
     */
    Codec<EcsPredicate> CODEC = Codec.either(ID_OBJECT_CODEC, INLINE_CODEC)
            .xmap(
                    either -> either.map(Function.identity(), Function.identity()),
                    pred -> EcsRegistries.getPredicateKey(pred) != null
                            ? Either.left(pred)
                            : Either.right(pred));

    static void registerType(Identifier id, MapCodec<? extends EcsPredicate> codec) {
        PREDICATE_TYPES.put(id, codec);
    }

    MapCodec<? extends EcsPredicate> codec();

    Identifier identifier();

    Object check(OriginSource source, @Nullable EcsEntityInstance self);

    Collection<Class<? extends OriginSourceEvent>> recheckOn();
}
