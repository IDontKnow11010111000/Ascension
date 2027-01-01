package net.zic.ascension.client.color.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public interface BlockTintSource {
    int calculate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos);

    MapCodec<? extends BlockTintSource> type();
}
