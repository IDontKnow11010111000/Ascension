package net.zic.ascension.impl.core.component.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.impl.core.component.BaseComponent;

import java.util.List;

@RegisterEcsComponent
public class BlockUseComponent extends BaseComponent {
    private final List<Identifier> useOrder;

    public BlockUseComponent(List<Identifier> useOrder) {
        this.useOrder = List.copyOf(useOrder);
    }

    public List<Identifier> getUseOrder() {
        return useOrder;
    }

    @Override
    public MapCodec<BlockUseComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BlockUseComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.list(Identifier.CODEC).fieldOf("system_order").forGetter(BlockUseComponent::getUseOrder))
                .apply(instance, BlockUseComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BlockUseComponent> streamCodec() {
        return StreamCodec.composite(
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), BlockUseComponent::getUseOrder,
                BlockUseComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/block_use");
    }
}
