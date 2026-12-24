package net.zic.ascension.impl.core.system;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.system.RegistrationSystem;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.component.EcsComponentHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.impl.datapack.component.item.*;
import net.zic.ascension.impl.core.component.item.*;
import net.minecraft.world.item.*;
import net.zic.ascension.impl.core.event.RegisteredEvent;
import net.zic.ascension.common.item.ModItems;

import java.util.Map;
import java.util.HashMap;
import java.util.Collection;

/**
 * The system which handles *all* item component shenanigans...
 */
public final class BaseItemSystem implements RegistrationSystem {
    public static final Map<Identifier, DeferredItem<Item>> items = new HashMap<>();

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

        items.put(source.getEcsEntityId(), ModItems.ITEMS.registerItem(name, properties -> {
            properties.stacksTo(stackSize);

            SystemRegistry.ITEM_SYSTEMS.values().forEach(system -> system.onRegister(properties, source));

            return new Item(properties);
        }));
    }

    public static Map<Identifier, DeferredItem<Item>> getItems() {
        return items;
    }
}
