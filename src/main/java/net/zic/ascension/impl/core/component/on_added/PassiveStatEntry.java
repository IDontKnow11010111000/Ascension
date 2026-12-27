package net.zic.ascension.impl.core.component.on_added;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.zenithlib.stats.Stat;
import net.zic.zenithlib.value_containers.typed.Modifier;

public class PassiveStatEntry {
    private final Identifier id;
    private final Identifier group;
    private final Identifier stat;
    private final Double value;
    private final boolean flat;
    private final int opGroup;

    public PassiveStatEntry(Identifier id, Identifier group, Identifier stat, int opGroup, Double value, boolean flat) {
        this.id = id;
        this.group = group;
        this.stat = stat;
        this.value = value;
        this.opGroup = opGroup;
        this.flat = flat;
    }

    public Identifier getId() {
        return id;
    }

    public Identifier getGroup() {
        return group;
    }

    public Modifier<Double> buildModifier() {
        return flat ? Modifier.flat(id, opGroup, value) : Modifier.multiplier(id, group, opGroup, value);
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

    public static MapCodec<PassiveStatEntry> codec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(Identifier.CODEC.fieldOf("id").forGetter(PassiveStatEntry::getId),
                        Identifier.CODEC.fieldOf("group").forGetter(PassiveStatEntry::getGroup),
                        Identifier.CODEC.fieldOf("stat").forGetter(PassiveStatEntry::getStat),
                        Codec.INT.fieldOf("op_group").forGetter(PassiveStatEntry::getOpGroup),
                        Codec.DOUBLE.fieldOf("value").forGetter(PassiveStatEntry::getValue),
                        Codec.BOOL.fieldOf("flat").forGetter(PassiveStatEntry::getFlat))
                .apply(instance, PassiveStatEntry::new));
    }

    public static StreamCodec<RegistryFriendlyByteBuf, PassiveStatEntry> streamCodec() {
        return StreamCodec.composite(Identifier.STREAM_CODEC, PassiveStatEntry::getId, Identifier.STREAM_CODEC,
                PassiveStatEntry::getGroup,
                Identifier.STREAM_CODEC, PassiveStatEntry::getStat, ByteBufCodecs.INT,
                PassiveStatEntry::getOpGroup, ByteBufCodecs.DOUBLE, PassiveStatEntry::getValue, ByteBufCodecs.BOOL,
                PassiveStatEntry::getFlat, PassiveStatEntry::new).cast();
    }
}
