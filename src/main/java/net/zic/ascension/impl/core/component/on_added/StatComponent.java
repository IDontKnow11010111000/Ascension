package net.zic.ascension.impl.core.component.on_added;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.impl.core.component.BaseComponent;

import java.util.List;

@RegisterEcsComponent
public class StatComponent extends BaseComponent {
    private final List<StatEntry> stats;

    public StatComponent(List<StatEntry> stats) {
        this.stats = List.copyOf(stats);
    }

    public List<StatEntry> getStats() {
        return stats;
    }

    @Override
    public MapCodec<? extends EcsComponent<Data>> codec() {
        return getCodec();
    }

    public static MapCodec<? extends EcsComponent<Data>> getCodec() {
        return RecordCodecBuilder
                .<StatComponent>mapCodec(instance -> instance
                        .group(Codec.list(StatEntry.codec().codec()).fieldOf("stats")
                                .forGetter(StatComponent::getStats))
                        .apply(instance, StatComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, StatComponent> streamCodec() {
        return StreamCodec.composite(
                StatEntry.streamCodec().apply(ByteBufCodecs.list()),
                StatComponent::getStats,
                StatComponent::new);
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "on_added/stat");
    }
}
