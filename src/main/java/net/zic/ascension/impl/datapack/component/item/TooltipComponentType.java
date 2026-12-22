package net.zic.ascension.impl.datapack.component.item;

import com.mojang.serialization.MapCodec;
import net.zic.ascension.AscensionCraft;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.api.tooltip.AscensionItemTooltipDefinition;
import net.zic.ascension.impl.core.component.item.TooltipComponent;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class TooltipComponentType extends EcsComponentType {
    @Override
    public Identifier asIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/tooltip_component");
    }

    @Override
    public MapCodec<TooltipComponent> codec() {
        return RecordCodecBuilder.<TooltipComponent>mapCodec(instance -> instance.group(
                AscensionItemTooltipDefinition.CODEC.fieldOf("tooltip").forGetter(TooltipComponent::getItemTooltip))
                .apply(instance, TooltipComponent::new));
    }
}
