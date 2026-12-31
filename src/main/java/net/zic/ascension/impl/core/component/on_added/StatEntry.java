package net.zic.ascension.impl.core.component.on_added;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.zic.zenithlib.stats.ZenithStatHelper;
import net.zic.zenithlib.stats.Stat;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.zenithlib.value_containers.typed.Modifier;

import java.util.Optional;

public class StatEntry {
    private final Optional<Identifier> id;
    private final Identifier group;
    private final Identifier stat;
    private final Double value;
    private final boolean flat;
    private final int opGroup;

    public StatEntry(Optional<Identifier> id, Identifier group, Identifier stat, int opGroup, Double value,
            boolean flat) {
        this.id = id;
        this.group = group;
        this.stat = stat;
        this.value = value;
        this.opGroup = opGroup;
        this.flat = flat;
    }

    public Optional<Identifier> getId() {
        return id;
    }

    public Identifier getGroup() {
        return group;
    }

    public Modifier<Double> buildModifier(Identifier baseId) {
        if (id.isEmpty()) {
            return flat ? Modifier.flat(baseId, opGroup, value) : Modifier.multiplier(baseId, group, opGroup, value);
        } else {
            return flat ? Modifier.flat(id.get(), opGroup, value)
                    : Modifier.multiplier(id.get(), group, opGroup, value);
        }
    }

    public Identifier getStat() {
        return stat;
    }

    public int getOpGroup() {
        return opGroup;
    }

    public Double getValue() {
        return value;
    }

    public boolean getFlat() {
        return flat;
    }

    public Identifier resolvedId(Identifier ownerId) {
        return id.orElse(ownerId);
    }

    public void applyScaled(OriginSource source, Identifier ownerId, double scale) {
        if (!Double.isFinite(scale) || Math.abs(scale) <= 1e-12) {
            return;
        }
        Stat targetStat = ZenithStatHelper.stat(stat);
        if (targetStat == null) {
            return;
        }
        Identifier modifierId = resolvedId(ownerId);
        double scaledValue = value * scale;
        if (flat) {
            source.addFlatStatModifier(targetStat, Modifier.flat(modifierId, opGroup, scaledValue));
        } else {
            source.addMultiplierStatModifier(targetStat, Modifier.multiplier(modifierId, group, opGroup, scaledValue));
        }
    }

    public void remove(OriginSource source, Identifier ownerId) {
        Stat targetStat = ZenithStatHelper.stat(stat);
        if (targetStat != null) {
            source.removeStatModifier(targetStat, resolvedId(ownerId));
        }
    }

    public static MapCodec<StatEntry> codec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(Identifier.CODEC.optionalFieldOf("id").forGetter(StatEntry::getId),
                        Identifier.CODEC.fieldOf("group").forGetter(StatEntry::getGroup),
                        Identifier.CODEC.fieldOf("stat").forGetter(StatEntry::getStat),
                        Codec.INT.fieldOf("op_group").forGetter(StatEntry::getOpGroup),
                        Codec.DOUBLE.fieldOf("value").forGetter(StatEntry::getValue),
                        Codec.BOOL.fieldOf("flat").forGetter(StatEntry::getFlat))
                .apply(instance, StatEntry::new));
    }

    public static StreamCodec<RegistryFriendlyByteBuf, StatEntry> streamCodec() {
        return StreamCodec.composite(ByteBufCodecs.optional(Identifier.STREAM_CODEC), StatEntry::getId,
                Identifier.STREAM_CODEC,
                StatEntry::getGroup,
                Identifier.STREAM_CODEC, StatEntry::getStat, ByteBufCodecs.INT,
                StatEntry::getOpGroup, ByteBufCodecs.DOUBLE, StatEntry::getValue, ByteBufCodecs.BOOL,
                StatEntry::getFlat, StatEntry::new).cast();
    }
}
