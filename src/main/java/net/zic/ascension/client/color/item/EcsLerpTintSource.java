package net.zic.ascension.client.color.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.client.color.TintColorCodec;
import net.zic.ascension.impl.core.predicate.Operand;
import org.jetbrains.annotations.Nullable;

public record EcsLerpTintSource(
        Operand predicate,
        int start,
        int end,
        boolean useAlpha) implements ItemTintSource {
    public static final MapCodec<EcsLerpTintSource> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Operand.CODEC.fieldOf("predicate").forGetter(EcsLerpTintSource::predicate),
            TintColorCodec.COLOR_CODEC.fieldOf("start").forGetter(EcsLerpTintSource::start),
            TintColorCodec.COLOR_CODEC.fieldOf("end").forGetter(EcsLerpTintSource::end),
            Codec.BOOL.optionalFieldOf("use_alpha", false).forGetter(EcsLerpTintSource::useAlpha))
            .apply(i, EcsLerpTintSource::new));

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
        OriginSource source = entity != null ? AscensionOriginSourceHelper.getEntitySource(entity) : null;
        float t = (float) PredicateCompiler.compileOperand(predicate).eval(source, null);
        return TintColorCodec.lerpArgb(t, start, end, useAlpha);
    }

    @Override
    public MapCodec<? extends ItemTintSource> type() {
        return MAP_CODEC;
    }
}
