package net.zic.ascension.client.color.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.zic.ascension.client.color.TintColorCodec;
import org.jetbrains.annotations.Nullable;

public record BlockLerpTintSource(
        BlockNumberProvider predicate,
        int start,
        int end,
        boolean useAlpha) implements BlockTintSource {
    public static final MapCodec<BlockLerpTintSource> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockNumberProvider.CODEC.fieldOf("predicate").forGetter(BlockLerpTintSource::predicate),
            TintColorCodec.COLOR_CODEC.fieldOf("start").forGetter(BlockLerpTintSource::start),
            TintColorCodec.COLOR_CODEC.fieldOf("end").forGetter(BlockLerpTintSource::end),
            Codec.BOOL.optionalFieldOf("use_alpha", false).forGetter(BlockLerpTintSource::useAlpha))
            .apply(i, BlockLerpTintSource::new));

    @Override
    public int calculate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
        float t = (float) predicate.evaluate(state, level, pos);
        return TintColorCodec.lerpArgb(t, start, end, useAlpha);
    }

    @Override
    public MapCodec<? extends BlockTintSource> type() {
        return MAP_CODEC;
    }
}
