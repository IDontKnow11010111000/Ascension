package net.zic.ascension.impl.core.system.item;

import net.zic.ascension.api.ascension.core.system.ItemSystem;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.impl.core.component.item.*;
import net.minecraft.world.item.*;
import net.minecraft.world.food.FoodProperties;

import java.util.Optional;

/**
 * A system which makes the tooltip fancy (needs TooltipComponent)
 */
public class TooltipSystem implements ItemSystem {
    public void onRegister(Item.Properties properties, EcsEntity entity) {
    }
}
