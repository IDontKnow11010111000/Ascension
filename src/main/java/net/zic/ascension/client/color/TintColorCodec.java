package net.zic.ascension.client.color;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.util.ARGB;

public final class TintColorCodec {
    private TintColorCodec() {
    }

    public static final Codec<Integer> COLOR_CODEC = Codec.either(Codec.INT, Codec.STRING).comapFlatMap(
            either -> either.map(
                    DataResult::success,
                    TintColorCodec::parseHexColor),
            Either::left);

    private static DataResult<Integer> parseHexColor(String raw) {
        String s = raw.trim();
        if (s.startsWith("#"))
            s = s.substring(1);
        else if (s.startsWith("0x") || s.startsWith("0X"))
            s = s.substring(2);
        try {
            long parsed = Long.parseLong(s, 16);
            return DataResult.success((int) parsed);
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "Invalid hex color: '" + raw + "'");
        }
    }

    public static int applyAlphaMode(int argb, boolean useAlpha) {
        return useAlpha ? argb : ARGB.opaque(argb);
    }

    public static int lerpArgb(float t, int c0, int c1, boolean useAlpha) {
        t = Math.clamp(t, 0.0f, 1.0f);
        int a = useAlpha ? Math.round(ARGB.alpha(c0) + (ARGB.alpha(c1) - ARGB.alpha(c0)) * t) : 255;
        int r = Math.round(ARGB.red(c0) + (ARGB.red(c1) - ARGB.red(c0)) * t);
        int g = Math.round(ARGB.green(c0) + (ARGB.green(c1) - ARGB.green(c0)) * t);
        int b = Math.round(ARGB.blue(c0) + (ARGB.blue(c1) - ARGB.blue(c0)) * t);
        return ARGB.color(a, r, g, b);
    }
}
