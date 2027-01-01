package net.zic.ascension.impl.core.system.item;

import net.zic.ascension.api.ascension.core.system.ItemSystem;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.impl.core.component.item.*;
import net.minecraft.world.item.*;
import net.zic.ascension.AscensionCraft;
import net.minecraft.world.food.FoodProperties;

import java.util.Optional;

/**
 * A system which gives items food properties (needs FoodComponent)
 */
public class FoodSystem implements ItemSystem {
    public void onRegister(Item.Properties properties, EcsEntity entity) {
        Optional<FoodComponent> component = entity.getComponent(FoodComponent.class, AscensionCraft.prefix("food"));

        if (component.isPresent()) {
            FoodProperties.Builder builder = new FoodProperties.Builder().nutrition(component.get().getNutrition())
                    .saturationModifier(component.get().getSaturationModifier());
            if (component.get().getAlwaysEdible())
                builder.alwaysEdible();
            FoodProperties food = builder.build();

            properties.food(food);

            return;
        }
    }
}
