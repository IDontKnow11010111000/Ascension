package net.zic.ascension.impl.core.component.item;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import io.netty.buffer.ByteBuf;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.impl.core.component.*;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;

import java.util.List;

/**
 * The base componet type, which contains things all components share
 */
@RegisterEcsComponent
public class ItemUseComponent
        extends BaseComponent {
    private final List<Identifier> useOrder;

    public ItemUseComponent(List<Identifier> useOrder) {
        this.useOrder = useOrder;
    }

    public List<Identifier> getUseOrder() {
        return useOrder;
    }

    @Override
    public MapCodec<ItemUseComponent> codec() {
        return getCodec();
    }

    public static MapCodec<ItemUseComponent> getCodec() {
        return RecordCodecBuilder
                .<ItemUseComponent>mapCodec(
                        instance -> instance.group(
                                Codec.list(Identifier.CODEC).fieldOf("system_order")
                                        .forGetter(ItemUseComponent::getUseOrder))
                                .apply(instance, ItemUseComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, ItemUseComponent> streamCodec() {
        return StreamCodec.composite(Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), ItemUseComponent::getUseOrder,
                ItemUseComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/item_use_component");
    }
}
