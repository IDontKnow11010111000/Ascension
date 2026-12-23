package net.zic.ascension.impl.core.component.item;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.datapack.component.item.TooltipComponentType;
import net.zic.ascension.impl.core.component.BaseComponent;

/**
 * The Tooltip component which just holds a type of item tooltip
 */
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

    public EcsComponentType getType() {
        return new TooltipComponentType();
    }
}
