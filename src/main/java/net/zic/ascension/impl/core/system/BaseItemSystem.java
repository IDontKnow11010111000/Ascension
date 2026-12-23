package net.zic.ascension.impl.core.system;

import net.zic.ascension.api.ascension.core.system.RegistrationSystem;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.component.EcsComponentHolder;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.impl.datapack.component.item.*;
import net.zic.ascension.impl.core.component.item.*;
import net.minecraft.world.item.*;
import net.zic.ascension.impl.core.event.RegisteredEvent;
import net.zic.ascension.common.item.ModItems;

/**
 * The system which handles *all* item component shenanigans...
 */
public class BaseItemSystem implements RegistrationSystem {
    @Override
    public void onRegister(RegisteredEvent event) {
        EcsEntityInstance source = event.getSource().getEcsEntityInstance();
        EcsComponentHolder components = source.getComponentHolder();
        if (!components.hasComponent(ItemComponentType.IDENTIFIER)) {
            return;
        }

        EcsComponentInstance<?> component = components.getComponent(ItemComponentType.IDENTIFIER);
        String name = component.asComponent(ItemComponent.class)
                .getItemName();
        Integer stackSize = component
                .asComponent(ItemComponent.class).getStackSize();

        ModItems.ITEMS.registerItem(name, properties -> {
            properties.stacksTo(stackSize);

            SystemRegistry.ITEM_SYSTEMS.values().forEach(system -> system.onRegister(properties, source));

            return new Item(properties);
        });
    }
}
