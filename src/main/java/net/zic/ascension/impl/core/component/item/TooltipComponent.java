package net.zic.ascension.impl.core.component.item;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.impl.core.component.BaseComponent;
import net.zic.ascension.api.tooltip.AscensionItemTooltipDefinition;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;

/**
 * The Tooltip component which just holds a type of item tooltip
 */
@RegisterEcsComponent
public class TooltipComponent extends BaseComponent {
    private final AscensionItemTooltipDefinition itemTooltip;

    public TooltipComponent(AscensionItemTooltipDefinition itemTooltip) {
        this.itemTooltip = itemTooltip;
    }

    public AscensionItemTooltipDefinition getItemTooltip() {
        return itemTooltip;
    }

    @Override
    public MapCodec<TooltipComponent> codec() {
        return getCodec();
    }

    public static MapCodec<TooltipComponent> getCodec() {
        return RecordCodecBuilder.<TooltipComponent>mapCodec(instance -> instance.group(
                AscensionItemTooltipDefinition.CODEC.fieldOf("tooltip").forGetter(TooltipComponent::getItemTooltip))
                .apply(instance, TooltipComponent::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/tooltip_component");
    }
}
