package net.zic.ascension.client.color.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;

import java.util.HashMap;
import java.util.Map;

public final class BlockTintSources {
    private static final Map<Identifier, MapCodec<? extends BlockTintSource>> REGISTRY = new HashMap<>();
    private static boolean bootstrapped = false;

    public static final Codec<BlockTintSource> CODEC = Identifier.CODEC.dispatch(
            source -> REGISTRY.entrySet().stream()
                    .filter(e -> e.getValue().equals(source.type()))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElseThrow(),
            id -> REGISTRY.get(id));

    private BlockTintSources() {
    }

    public static void bootstrap() {
        if (bootstrapped) {
            return;
        }
        bootstrapped = true;
        BlockNumberProvider.bootstrap();
        REGISTRY.put(AscensionCraft.prefix("constant_tint"), BlockConstantTintSource.MAP_CODEC);
        REGISTRY.put(AscensionCraft.prefix("lerp_tint"), BlockLerpTintSource.MAP_CODEC);
        REGISTRY.put(AscensionCraft.prefix("gradient_tint"), BlockGradientTintSource.MAP_CODEC);
        REGISTRY.put(AscensionCraft.prefix("channel_tint"), BlockChannelTintSource.MAP_CODEC);
        REGISTRY.put(AscensionCraft.prefix("biome_tint"), BlockBiomeTintSource.MAP_CODEC);
    }
}
