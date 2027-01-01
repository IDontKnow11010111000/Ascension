package net.zic.ascension.client.color.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public record BlockChannelTintSource(
        BlockNumberProvider r,
        BlockNumberProvider g,
        BlockNumberProvider b,
        Optional<BlockNumberProvider> a,
        boolean normalized) implements BlockTintSource {
    public static final MapCodec<BlockChannelTintSource> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockNumberProvider.CODEC.fieldOf("r").forGetter(BlockChannelTintSource::r),
            BlockNumberProvider.CODEC.fieldOf("g").forGetter(BlockChannelTintSource::g),
            BlockNumberProvider.CODEC.fieldOf("b").forGetter(BlockChannelTintSource::b),
            BlockNumberProvider.CODEC.optionalFieldOf("a").forGetter(BlockChannelTintSource::a),
            Codec.BOOL.optionalFieldOf("normalized", true).forGetter(BlockChannelTintSource::normalized))
            .apply(i, BlockChannelTintSource::new));

    private static int toByte(double raw, boolean normalized) {
        double scaled = normalized ? raw * 255.0 : raw;
        return Math.clamp((int) Math.round(scaled), 0, 255);
    }

    @Override
    public int calculate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
        int red = toByte(r.evaluate(state, level, pos), normalized);
        int green = toByte(g.evaluate(state, level, pos), normalized);
        int blue = toByte(b.evaluate(state, level, pos), normalized);
        int alpha = a.map(op -> toByte(op.evaluate(state, level, pos), normalized)).orElse(255);
        return ARGB.color(alpha, red, green, blue);
    }

    @Override
    public MapCodec<? extends BlockTintSource> type() {
        return MAP_CODEC;
    }
}
