package net.zic.ascension.client.color.item;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.client.color.TintColorCodec;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.impl.core.predicate.Operand;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public record EcsGradientTintSource(
        Operand predicate,
        List<Stop> stops,
        boolean useAlpha) implements ItemTintSource {

    public record Stop(float pos, int color) {
        public static final Codec<Stop> FULL_CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.fieldOf("pos").forGetter(Stop::pos),
                TintColorCodec.COLOR_CODEC.fieldOf("color").forGetter(Stop::color)).apply(i, Stop::new));
    }

    private static final Codec<List<Stop>> STOPS_CODEC = Codec.either(
            Stop.FULL_CODEC.listOf(),
            TintColorCodec.COLOR_CODEC.listOf()).xmap(
                    either -> either.map(
                            explicit -> explicit.stream().sorted(Comparator.comparingDouble(Stop::pos)).toList(),
                            colors -> {
                                if (colors.isEmpty()) {
                                    return List.of();
                                }
                                if (colors.size() == 1) {
                                    return List.of(new Stop(0.0f, colors.getFirst()));
                                }
                                List<Stop> generated = new ArrayList<>(colors.size());
                                for (int idx = 0; idx < colors.size(); idx++) {
                                    generated.add(new Stop((float) idx / (colors.size() - 1), colors.get(idx)));
                                }
                                return List.copyOf(generated);
                            }),
                    Either::left);

    public static final MapCodec<EcsGradientTintSource> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Operand.CODEC.fieldOf("predicate").forGetter(EcsGradientTintSource::predicate),
            STOPS_CODEC.fieldOf("colors").forGetter(EcsGradientTintSource::stops),
            Codec.BOOL.optionalFieldOf("use_alpha", false).forGetter(EcsGradientTintSource::useAlpha))
            .apply(i, EcsGradientTintSource::new));

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
        if (stops.isEmpty()) {
            return -1;
        }
        if (stops.size() == 1) {
            return TintColorCodec.applyAlphaMode(stops.getFirst().color(), useAlpha);
        }

        OriginSource source = entity != null ? AscensionOriginSourceHelper.getOriginSource(entity) : null;
        float t = Math.clamp((float) PredicateCompiler.compileOperand(predicate).eval(source, null), 0.0f, 1.0f);

        if (t <= stops.getFirst().pos()) {
            return TintColorCodec.applyAlphaMode(stops.getFirst().color(), useAlpha);
        }
        if (t >= stops.getLast().pos()) {
            return TintColorCodec.applyAlphaMode(stops.getLast().color(), useAlpha);
        }

        for (int idx = 0; idx < stops.size() - 1; idx++) {
            Stop a = stops.get(idx);
            Stop b = stops.get(idx + 1);
            if (t >= a.pos() && t <= b.pos()) {
                float span = b.pos() - a.pos();
                float localT = span <= 1e-6f ? 0.0f : (t - a.pos()) / span;
                return TintColorCodec.lerpArgb(localT, a.color(), b.color(), useAlpha);
            }
        }
        return TintColorCodec.applyAlphaMode(stops.getLast().color(), useAlpha);
    }

    @Override
    public MapCodec<? extends ItemTintSource> type() {
        return MAP_CODEC;
    }
}
