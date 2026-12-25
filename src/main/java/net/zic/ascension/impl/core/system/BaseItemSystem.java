package net.zic.ascension.impl.core.system;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.system.RegistrationSystem;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.neoforged.neoforge.registries.DeferredItem;
import net.zic.ascension.impl.core.component.item.*;
import net.minecraft.world.item.*;
import net.zic.ascension.common.item.ModItems;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;

import java.util.Map;
import java.util.HashMap;
import java.util.Optional;

/**
 * The system which handles *all* item component shenanigans...
 */
public final class BaseItemSystem implements RegistrationSystem {
    public static final Map<Identifier, DeferredItem<Item>> items = new HashMap<>();

    @Override
    public void onRegister(Identifier name, EcsEntity source) {
        Optional<ItemComponent> component = source.getComponent(ItemComponent.class);

        if (component.isPresent()) {
            String item_name = component.get().getItemName();
            Integer stackSize = component.get().getStackSize();

            items.put(name, ModItems.ITEMS.registerItem(item_name, properties -> {
                properties.stacksTo(stackSize);

                SystemRegistry.ITEM_SYSTEMS.values().forEach(system -> system.onRegister(properties, source));

                return new Item(properties);
            }));
        }
    }

    public static Map<Identifier, DeferredItem<Item>> getItems() {
        return items;
    }
}
