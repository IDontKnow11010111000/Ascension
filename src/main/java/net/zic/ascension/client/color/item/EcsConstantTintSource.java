package net.zic.ascension.client.color.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.zic.ascension.client.color.TintColorCodec;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public record EcsConstantTintSource(int color, boolean useAlpha) implements ItemTintSource {
    public static final MapCodec<EcsConstantTintSource> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            TintColorCodec.COLOR_CODEC.fieldOf("color").forGetter(EcsConstantTintSource::color),
            Codec.BOOL.optionalFieldOf("use_alpha", false).forGetter(EcsConstantTintSource::useAlpha))
            .apply(i, EcsConstantTintSource::new));

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
        return TintColorCodec.applyAlphaMode(color, useAlpha);
    }

    @Override
    public MapCodec<? extends ItemTintSource> type() {
        return MAP_CODEC;
    }
}
