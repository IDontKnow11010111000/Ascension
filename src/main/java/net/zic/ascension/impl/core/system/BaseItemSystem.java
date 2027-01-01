package net.zic.ascension.impl.core.system;

import net.zic.ascension.impl.core.component.block.BlockComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.common.item.EcsItem;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.api.ascension.core.system.RegistrationSystem;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.neoforged.neoforge.registries.DeferredItem;
import net.zic.ascension.impl.core.component.item.*;
import net.zic.ascension.api.ascension.core.system.ItemSystem;
import net.minecraft.world.item.*;
import net.zic.ascension.common.item.ModItems;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.minecraft.world.item.component.*;

import java.util.function.Consumer;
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
        Optional<ItemComponent> component = source.getComponent(ItemComponent.class,
                ItemComponent.getIdentifier());

        if (source.getComponent(BlockComponent.class, BlockComponent.getIdentifier()).isPresent()) {
            return;
        }

        if (component.isPresent()) {
            String item_name = component.get().getItemName();
            Integer stackSize = component.get().getStackSize();

            items.put(name, ModItems.ITEMS.registerItem(item_name, properties -> {
                properties.stacksTo(stackSize);

                SystemRegistry.ITEM_SYSTEMS.values().forEach(system -> system.onRegister(properties, source));

                return new EcsItem(properties, name);
            }));
        }
    }

    /**
     * Tries the item systems in the order they appear in ItemUseComponent, and
     * returns the first result or InteractionResult.PASS otherwise
     */
    public InteractionResult onUse(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        var holder = EcsRegistries.ECS_ENTITY_REGISTRY
                .get(((EcsItem) stack.getItem()).getEcsEntityId());

        if (holder.isEmpty()) {
            AscensionCraft.LOGGER.error(
                    "Item with reference to unknown EcsEntity found: " + ((EcsItem) stack.getItem()).getEcsEntityId());
            return InteractionResult.PASS;
        }

        Optional<ItemUseComponent> component = holder.get().value().getComponent(ItemUseComponent.class,
                ItemUseComponent.getIdentifier());

        if (component.isPresent()) {
            for (Identifier id : component.get().getUseOrder()) {
                ItemSystem system = SystemRegistry.safeAccess(SystemRegistry.ITEM_SYSTEMS, id);

                if (system == null) {
                    AscensionCraft.LOGGER.error("Unknown system in ItemUseSystem: {} on entity: {}", id,
                            ((EcsItem) stack.getItem()).getEcsEntityId());
                    continue;
                }

                Optional<InteractionResult> result = system.onUse(level, player, hand);
                if (result.isPresent()) {
                    return result.get();
                }
            }
        }

        return InteractionResult.PASS;
    }

    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flag) {
        Identifier ecsEntity = ((EcsItem) stack.getItem()).getEcsEntityId();
        var holder = EcsRegistries.ECS_ENTITY_REGISTRY
                .get(ecsEntity);

        if (holder.isEmpty()) {
            AscensionCraft.LOGGER.error(
                    "Item with reference to unknown EcsEntity found: " + ecsEntity);
            return;
        }
    }

    public static Map<Identifier, DeferredItem<Item>> getItems() {
        return items;
    }

}
