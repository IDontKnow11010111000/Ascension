package net.zic.ascension.impl.core.component.item;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import net.zic.ascension.impl.core.component.BaseComponent;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;

/**
 * The Tooltip component which just holds a type of item tooltip
 */
@RegisterEcsComponent
public class ItemComponent extends BaseComponent {
    private final String itemName;
    private final Integer stackSize;

    public ItemComponent(String itemName, Integer stackSize) {
        this.itemName = itemName;
        this.stackSize = stackSize;
    }

    public String getItemName() {
        return itemName;
    }

    public Integer getStackSize() {
        return stackSize;
    }

    @Override
    public MapCodec<ItemComponent> codec() {
        return getCodec();
    }

    public static MapCodec<ItemComponent> getCodec() {
        return RecordCodecBuilder.<ItemComponent>mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("item_name").forGetter(ItemComponent::getItemName),
                Codec.INT.fieldOf("stack_size").forGetter(ItemComponent::getStackSize))
                .apply(instance, ItemComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, ItemComponent> streamCodec() {
        return StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ItemComponent::getItemName, ByteBufCodecs.INT,
                ItemComponent::getStackSize, ItemComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/item_component");
    }
}
