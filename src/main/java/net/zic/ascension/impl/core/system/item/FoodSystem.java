package net.zic.ascension.impl.core.system.item;

import net.zic.ascension.api.ascension.core.system.ItemSystem;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.component.EcsComponentHolder;
import net.zic.ascension.impl.datapack.component.item.*;
import net.zic.ascension.impl.core.component.item.*;
import net.minecraft.world.item.*;
import net.minecraft.world.food.FoodProperties;

public class FoodSystem implements ItemSystem {
    public void onRegister(Item.Properties properties, EcsEntityInstance entity) {
        EcsComponentHolder components = entity.getComponentHolder();

        if (!components.hasComponent(FoodComponentType.IDENTIFIER)) {
            return;
        }

        FoodComponent component = components.getComponent(FoodComponentType.IDENTIFIER)
                .asComponent(FoodComponent.class);

        FoodProperties.Builder builder = new FoodProperties.Builder().nutrition(component.getNutrition())
                .saturationModifier(component.getSaturationModifier());
        if (component.getAlwaysEdible())
            builder.alwaysEdible();
        FoodProperties food = builder.build();

        properties.food(food);

    }
}
