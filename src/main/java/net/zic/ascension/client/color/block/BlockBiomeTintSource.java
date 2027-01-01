package net.zic.ascension.client.color.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.zic.ascension.client.color.TintColorCodec;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public record BlockBiomeTintSource(Kind kind, int fallbackColor) implements BlockTintSource {

    public enum Kind {
        FOLIAGE("foliage"),
        GRASS("grass"),
        WATER("water");

        private final String serializedName;

        Kind(String serializedName) {
            this.serializedName = serializedName;
        }

        public static final Codec<Kind> CODEC = Codec.STRING
                .comapFlatMap(raw -> switch (raw.trim().toLowerCase(Locale.ROOT)) {
                    case "foliage" -> DataResult.success(FOLIAGE);
                    case "grass" -> DataResult.success(GRASS);
                    case "water" -> DataResult.success(WATER);
                    default -> DataResult.error(() -> "Unknown BlockBiomeTintSource kind: '" + raw + "'");
                }, k -> k.serializedName);
    }

    public static final MapCodec<BlockBiomeTintSource> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Kind.CODEC.optionalFieldOf("kind", Kind.FOLIAGE).forGetter(BlockBiomeTintSource::kind),
            TintColorCodec.COLOR_CODEC.optionalFieldOf("default", 0xFF48B518)
                    .forGetter(BlockBiomeTintSource::fallbackColor))
            .apply(i, BlockBiomeTintSource::new));

    @Override
    public int calculate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
        if (level == null || pos == null) {
            return ARGB.opaque(fallbackColor);
        }
        int sampled = switch (kind) {
            case FOLIAGE -> BiomeColors.getAverageFoliageColor(level, pos);
            case GRASS -> BiomeColors.getAverageGrassColor(level, pos);
            case WATER -> BiomeColors.getAverageWaterColor(level, pos);
        };
        return ARGB.opaque(sampled);
    }

    @Override
    public MapCodec<? extends BlockTintSource> type() {
        return MAP_CODEC;
    }
}
