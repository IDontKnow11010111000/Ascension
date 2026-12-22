package net.zic.ascension.impl.core.component.item;

import net.minecraft.network.chat.Component;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.datapack.component.item.TooltipComponentType;
import net.zic.ascension.impl.core.component.BaseComponent;
import net.zic.ascension.api.tooltip.AscensionItemTooltipDefinition;

/**
 * The Tooltip component which just holds a type of item tooltip
 */
public class TooltipComponent extends BaseComponent {
    private final AscensionItemTooltipDefinition itemTooltip;

    public TooltipComponent(AscensionItemTooltipDefinition itemTooltip) {
        this.itemTooltip = itemTooltip;
    }

    public AscensionItemTooltipDefinition getItemTooltip() {
        return itemTooltip;
    }

    public EcsComponentType getType() {
        return new TooltipComponentType();
    }
}
