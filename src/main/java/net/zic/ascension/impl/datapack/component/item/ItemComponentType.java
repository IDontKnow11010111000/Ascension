package net.zic.ascension.impl.datapack.component.item;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import net.zic.ascension.AscensionCraft;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.core.component.item.ItemComponent;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class ItemComponentType extends EcsComponentType {
    public static Identifier IDENTIFIER = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
            "item/item_component");

    @Override
    public MapCodec<ItemComponent> codec() {
        return RecordCodecBuilder.<ItemComponent>mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("item_name").forGetter(ItemComponent::getItemName),
                Codec.INT.fieldOf("stack_size").forGetter(ItemComponent::getStackSize))
                .apply(instance, ItemComponent::new));
    }
}
