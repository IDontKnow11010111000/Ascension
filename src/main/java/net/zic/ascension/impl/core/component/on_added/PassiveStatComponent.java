package net.zic.ascension.impl.core.component.on_added;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.impl.core.component.BaseComponent;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponent;

import java.util.List;

@RegisterEcsComponent
public class PassiveStatComponent extends BaseComponent {
    private final List<PassiveStatEntry> stats;

    public PassiveStatComponent(List<PassiveStatEntry> stats) {
        this.stats = stats;
    }

    public List<PassiveStatEntry> getStats() {
        return stats;
    }

    @Override
    public MapCodec<? extends EcsComponent<Data>> codec() {
        return getCodec();
    }

    public static MapCodec<? extends EcsComponent<Data>> getCodec() {
        return RecordCodecBuilder
                .<PassiveStatComponent>mapCodec(instance -> instance
                        .group(Codec.list(PassiveStatEntry.codec().codec()).fieldOf("stats")
                                .forGetter(PassiveStatComponent::getStats))
                        .apply(instance, PassiveStatComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, PassiveStatComponent> streamCodec() {
        return StreamCodec.composite(PassiveStatEntry.streamCodec().apply(ByteBufCodecs.list()),
                PassiveStatComponent::getStats, PassiveStatComponent::new);
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "on_added/passive_stat_component");
    }
}
