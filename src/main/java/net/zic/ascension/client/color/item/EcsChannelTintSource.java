package net.zic.ascension.client.color.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.impl.core.predicate.Operand;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public record EcsChannelTintSource(
        Operand r,
        Operand g,
        Operand b,
        Optional<Operand> a,
        boolean normalized) implements ItemTintSource {
    public static final MapCodec<EcsChannelTintSource> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Operand.CODEC.fieldOf("r").forGetter(EcsChannelTintSource::r),
            Operand.CODEC.fieldOf("g").forGetter(EcsChannelTintSource::g),
            Operand.CODEC.fieldOf("b").forGetter(EcsChannelTintSource::b),
            Operand.CODEC.optionalFieldOf("a").forGetter(EcsChannelTintSource::a),
            Codec.BOOL.optionalFieldOf("normalized", true).forGetter(EcsChannelTintSource::normalized))
            .apply(i, EcsChannelTintSource::new));

    private static int toByte(double raw, boolean normalized) {
        double scaled = normalized ? raw * 255.0 : raw;
        return Math.clamp((int) Math.round(scaled), 0, 255);
    }

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
        OriginSource source = entity != null ? AscensionOriginSourceHelper.getEntitySource(entity) : null;
        int red = toByte(PredicateCompiler.compileOperand(r).eval(source, null), normalized);
        int green = toByte(PredicateCompiler.compileOperand(g).eval(source, null), normalized);
        int blue = toByte(PredicateCompiler.compileOperand(b).eval(source, null), normalized);
        int alpha = a.map(op -> toByte(PredicateCompiler.compileOperand(op).eval(source, null), normalized))
                .orElse(255);
        return ARGB.color(alpha, red, green, blue);
    }

    @Override
    public MapCodec<? extends ItemTintSource> type() {
        return MAP_CODEC;
    }
}
