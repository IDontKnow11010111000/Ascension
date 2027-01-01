package net.zic.ascension.impl.core.system;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.api.ascension.core.system.RegistrationSystem;
import net.zic.ascension.common.blocks.EcsBlockEntity;
import net.zic.ascension.common.blocks.ModBlocks;
import net.zic.ascension.common.item.ModItems;
import net.zic.ascension.impl.core.component.block.BlockComponent;
import net.zic.ascension.impl.core.component.block.BlockEntityComponent;
import net.zic.ascension.impl.core.component.block.BlockPropertiesAssembler;
import net.zic.ascension.impl.core.component.item.ItemComponent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID)
public final class BaseBlockSystem implements RegistrationSystem {
    public static final Map<Identifier, DeferredBlock<Block>> blocks = new HashMap<>();
    public static final Map<Identifier, DeferredItem<Item>> blockItems = new HashMap<>();
    public static final Map<Identifier, BlockEntityType<EcsBlockEntity>> blockEntities = new HashMap<>();

    private record PendingBlockEntity(Identifier entityId, Identifier registryId, DeferredBlock<Block> block) {
    }

    private static final Map<Identifier, PendingBlockEntity> PENDING_BLOCK_ENTITIES = new LinkedHashMap<>();

    @Override
    public void onRegister(Identifier name, EcsEntity source) {
        Optional<BlockComponent> blockOpt = source.getComponent(
                BlockComponent.class,
                BlockComponent.getIdentifier());
        if (blockOpt.isEmpty()) {
            return;
        }

        BlockComponent blockComp = blockOpt.get();
        String blockName = blockComp.resolveBlockName(name);

        Optional<BlockEntityComponent> beOpt = source.getComponent(
                BlockEntityComponent.class,
                BlockEntityComponent.getIdentifier());
        Supplier<BlockEntityType<EcsBlockEntity>> beSupplier = beOpt.isPresent()
                ? () -> blockEntities.get(name)
                : () -> null;

        DeferredBlock<Block> registeredBlock = ModBlocks.BLOCKS.registerBlock(
                blockName,
                props -> BlockPropertiesAssembler.applyTo(props, source, name, beSupplier),
                () -> BlockPropertiesAssembler.assemble(source));
        blocks.put(name, registeredBlock);

        if (beOpt.isPresent()) {
            Identifier registryId = Identifier.fromNamespaceAndPath(name.getNamespace(), blockName);
            PENDING_BLOCK_ENTITIES.put(name, new PendingBlockEntity(name, registryId, registeredBlock));
        }

        if (blockComp.hasItem()) {
            Optional<ItemComponent> itemOpt = source.getComponent(
                    ItemComponent.class,
                    ItemComponent.getIdentifier());
            String itemName = itemOpt.map(ItemComponent::getItemName).orElse(blockName);
            Integer stackSize = itemOpt.map(ItemComponent::getStackSize).orElse(64);

            blockItems.put(name, ModItems.ITEMS.registerItem(itemName, properties -> {
                properties.useBlockDescriptionPrefix();
                if (stackSize != null) {
                    properties.stacksTo(stackSize);
                }
                SystemRegistry.ITEM_SYSTEMS.values().forEach(system -> system.onRegister(properties, source));
                return new BlockItem(registeredBlock.get(), properties);
            }));
        }
    }

    @SubscribeEvent
    public static void onRegisterBlockEntityTypes(RegisterEvent event) {
        if (!event.getRegistryKey().equals(Registries.BLOCK_ENTITY_TYPE)) {
            return;
        }
        for (PendingBlockEntity pending : PENDING_BLOCK_ENTITIES.values()) {
            event.register(Registries.BLOCK_ENTITY_TYPE, pending.registryId(), () -> {
                BlockEntityType<EcsBlockEntity> type = new BlockEntityType<>(
                        (pos, state) -> new EcsBlockEntity(
                                blockEntities.get(pending.entityId()),
                                pos,
                                state,
                                pending.entityId()),
                        false,
                        pending.block().get());
                blockEntities.put(pending.entityId(), type);
                return type;
            });
        }
    }

    public static Map<Identifier, DeferredBlock<Block>> getBlocks() {
        return blocks;
    }

    public static Map<Identifier, DeferredItem<Item>> getBlockItems() {
        return blockItems;
    }

    public static Map<Identifier, BlockEntityType<EcsBlockEntity>> getBlockEntities() {
        return blockEntities;
    }
}
