package net.zic.ascension.client.color.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.zic.ascension.client.color.TintColorCodec;
import org.jetbrains.annotations.Nullable;

public record BlockConstantTintSource(int color, boolean useAlpha) implements BlockTintSource {
    public static final MapCodec<BlockConstantTintSource> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            TintColorCodec.COLOR_CODEC.fieldOf("color").forGetter(BlockConstantTintSource::color),
            Codec.BOOL.optionalFieldOf("use_alpha", false).forGetter(BlockConstantTintSource::useAlpha))
            .apply(i, BlockConstantTintSource::new));

    @Override
    public int calculate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
        return TintColorCodec.applyAlphaMode(color, useAlpha);
    }

    @Override
    public MapCodec<? extends BlockTintSource> type() {
        return MAP_CODEC;
    }
}
