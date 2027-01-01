package net.zic.ascension.gametest;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.zic.ascension.common.blocks.EcsBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.common.blocks.EcsBlock;
import net.zic.ascension.common.data_components.OriginSourceItemData;
import net.zic.ascension.impl.core.component.block.BlockStatePropertiesComponent;

import java.util.function.Consumer;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID)
public final class EcsBlockAndModelGameTests {

    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS = DeferredRegister
            .create(Registries.TEST_FUNCTION, AscensionCraft.MOD_ID);

    static {
        TEST_FUNCTIONS.register("tinted_spirit_herb_properties_and_placement",
                () -> EcsBlockAndModelGameTests::testTintedSpiritHerbPropertiesAndPlacement);
        TEST_FUNCTIONS.register("formation_node_light_and_enum_state",
                () -> EcsBlockAndModelGameTests::testFormationNodeLightAndEnumState);
        TEST_FUNCTIONS.register("relic_blade_and_origin_source_item_round_trip",
                () -> EcsBlockAndModelGameTests::testRelicBladeAndOriginSourceItemRoundTrip);
        TEST_FUNCTIONS.register("block_entity_auto_registration_and_origin_source",
                () -> EcsBlockAndModelGameTests::testBlockEntityAutoRegistrationAndOriginSource);
        TEST_FUNCTIONS.register("block_entity_drop_and_replace_persistence",
                () -> EcsBlockAndModelGameTests::testBlockEntityDropAndReplacePersistence);
        TEST_FUNCTIONS.register("block_entity_detach_on_removal",
                () -> EcsBlockAndModelGameTests::testBlockEntityDetachOnRemoval);

    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(testId("ecs_block_model_env"));

        registerFunctionTest(event, env, "tinted_spirit_herb_properties_and_placement");
        registerFunctionTest(event, env, "formation_node_light_and_enum_state");
        registerFunctionTest(event, env, "relic_blade_and_origin_source_item_round_trip");
        registerFunctionTest(event, env, "block_entity_auto_registration_and_origin_source");
        registerFunctionTest(event, env, "block_entity_drop_and_replace_persistence");
        registerFunctionTest(event, env, "block_entity_detach_on_removal");

    }

    private static void registerFunctionTest(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> env,
            String name) {
        Identifier testId = testId(name);
        ResourceKey<Consumer<GameTestHelper>> fnKey = ResourceKey.create(Registries.TEST_FUNCTION, testId);
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(
                env,
                EMPTY_STRUCTURE,
                100,
                0,
                true);
        event.registerTest(testId, info -> new FunctionGameTestInstance(fnKey, info), data);
    }

    private static Identifier testId(String path) {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, path);
    }

    private static Identifier entityId(String path) {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "ecs_entities/" + path);
    }

    public static void testTintedSpiritHerbPropertiesAndPlacement(GameTestHelper helper) {
        Identifier blockId = AscensionCraft.prefix("test_tinted_spirit_herb");
        Block block = BuiltInRegistries.BLOCK.getValue(blockId);
        Item item = BuiltInRegistries.ITEM.getValue(blockId);

        helper.assertTrue(block != Blocks.AIR, "Expected test_tinted_spirit_herb block to be registered");
        helper.assertTrue(item instanceof BlockItem, "Expected test_tinted_spirit_herb BlockItem to be registered");
        helper.assertTrue(block instanceof EcsBlock, "Expected block to be an EcsBlock");

        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, block.defaultBlockState());
        BlockState placed = helper.getBlockState(pos);

        Property<?> ageProp = placed.getBlock().getStateDefinition().getProperty("age");
        helper.assertTrue(ageProp instanceof IntegerProperty, "Expected dynamic IntegerProperty 'age'");

        IntegerProperty age = (IntegerProperty) ageProp;
        helper.assertTrue(placed.getValue(age) == 0, "Expected default age == 0");

        helper.setBlock(pos, placed.setValue(age, 3));
        helper.assertTrue(helper.getBlockState(pos).getValue(age) == 3, "Expected age to update to 3");
        helper.succeed();
    }

    public static void testFormationNodeLightAndEnumState(GameTestHelper helper) {
        Identifier blockId = AscensionCraft.prefix("test_formation_node");
        Block block = BuiltInRegistries.BLOCK.getValue(blockId);
        helper.assertTrue(block != Blocks.AIR, "Expected test_formation_node block to be registered");

        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, block.defaultBlockState());
        BlockState offState = helper.getBlockState(pos);

        BooleanProperty litProp = (BooleanProperty) offState.getBlock().getStateDefinition().getProperty("lit");
        BlockStatePropertiesComponent.DynamicStringProperty elementProp = (BlockStatePropertiesComponent.DynamicStringProperty) offState
                .getBlock().getStateDefinition().getProperty("element");

        helper.assertTrue(litProp != null && !offState.getValue(litProp), "Expected default lit == false");
        helper.assertTrue(elementProp != null && "fire".equals(offState.getValue(elementProp)),
                "Expected default element == 'fire'");
        helper.assertTrue(offState.getLightEmission() == 0, "Expected light emission 0 when lit=false");

        BlockState onState = offState.setValue(litProp, true).setValue(elementProp, "water");
        helper.setBlock(pos, onState);
        BlockState updated = helper.getBlockState(pos);

        helper.assertTrue(updated.getLightEmission() == 14, "Expected light emission 14 when lit=true");
        helper.assertTrue("water".equals(updated.getValue(elementProp)), "Expected element == 'water'");
        helper.succeed();
    }

    public static void testRelicBladeAndOriginSourceItemRoundTrip(GameTestHelper helper) {
        Identifier itemId = AscensionCraft.prefix("test_tinted_relic_blade");
        Item blade = BuiltInRegistries.ITEM.getValue(itemId);
        helper.assertTrue(blade != Items.AIR, "Expected test_tinted_relic_blade to be registered");
        helper.assertTrue(blade.getDefaultMaxStackSize() == 1, "Expected stack_size == 1");

        OriginSource source = new OriginSource();
        Identifier herbEntityId = entityId("test/tinted_spirit_herb");
        AscensionOriginSourceHelper.addEcsEntity(source, herbEntityId);

        ItemStack stack = new ItemStack(blade);
        OriginSourceItemData serialized = OriginSourceItemData.fromOriginSource(source,
                helper.getLevel().registryAccess());
        helper.assertTrue(!serialized.isEmpty(),
                "Expected serialized OriginSourceItemData to contain ECS entity state");
        stack.set(OriginSourceItemData.TYPE.get(), serialized);

        OriginSource restored = stack.get(OriginSourceItemData.TYPE.get())
                .toOriginSource(helper.getLevel().registryAccess());
        helper.assertTrue(
                AscensionOriginSourceHelper.hasEcsEntity(restored, herbEntityId),
                "Expected restored OriginSource to preserve added ECS entity");
        helper.succeed();
    }

    public static void testBlockEntityAutoRegistrationAndOriginSource(GameTestHelper helper) {
        Identifier blockId = AscensionCraft.prefix("test_spirit_pedestal");
        Identifier entityId = entityId("test/spirit_pedestal");

        Block block = BuiltInRegistries.BLOCK.getValue(blockId);
        BlockEntityType<?> beType = BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(blockId);

        helper.assertTrue(block != Blocks.AIR, "Expected test_spirit_pedestal block to be registered");
        helper.assertTrue(beType != null, "Expected test_spirit_pedestal BlockEntityType to be registered");

        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, block.defaultBlockState());

        EcsBlockEntity ecsBe = helper.getBlockEntity(pos, EcsBlockEntity.class);
        helper.assertTrue(ecsBe != null, "Expected placed BlockEntity to be an EcsBlockEntity");
        helper.assertTrue(entityId.equals(ecsBe.getEcsEntityId()), "Expected EcsBlockEntity ID to match");

        OriginSource source = AscensionOriginSourceHelper.getBlockEntitySource(ecsBe);
        helper.assertTrue(source != null, "Expected OriginSource to be attached on load");
        helper.assertTrue(source.isAttachedToBlockEntity(ecsBe), "Expected OriginSource to track attached BlockEntity");
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(
                    AscensionOriginSourceHelper.hasEcsEntity(source, entityId),
                    "Expected EcsBlockEntity to automatically add its own EcsEntity on load");
            helper.succeed();
        });

        helper.assertTrue(
                block.defaultBlockState().getTicker(helper.getLevel(), beType) == null,
                "Expected getTicker to return null when tick_server is false");

        helper.succeed();
    }

    public static void testBlockEntityDropAndReplacePersistence(GameTestHelper helper) {
        Identifier blockId = AscensionCraft.prefix("test_spirit_pedestal");
        Identifier condA = entityId("test/cond_a");
        Block block = BuiltInRegistries.BLOCK.getValue(blockId);

        BlockPos pos1 = new BlockPos(1, 1, 1);
        helper.setBlock(pos1, block.defaultBlockState());
        EcsBlockEntity firstBe = helper.getBlockEntity(pos1, EcsBlockEntity.class);
        OriginSource firstSource = firstBe.getOriginSource();

        AscensionOriginSourceHelper.addEcsEntity(firstSource, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(firstSource, condA), "Added cond_a to first BE");

        OriginSourceItemData itemData = OriginSourceItemData.fromOriginSource(
                firstSource,
                helper.getLevel().registryAccess());
        helper.assertTrue(!itemData.isEmpty(), "Expected non-empty OriginSourceItemData from mutated BE");

        ItemStack droppedStack = new ItemStack(block.asItem());
        droppedStack.set(OriginSourceItemData.TYPE.get(), itemData);

        BlockPos pos2 = new BlockPos(2, 1, 1);
        helper.setBlock(pos2, block.defaultBlockState());
        block.setPlacedBy(helper.getLevel(), helper.absolutePos(pos2), helper.getBlockState(pos2), null, droppedStack);

        helper.runAfterDelay(1, () -> {
            EcsBlockEntity secondBe = helper.getBlockEntity(pos2, EcsBlockEntity.class);
            OriginSource secondSource = AscensionOriginSourceHelper.getBlockEntitySource(secondBe);

            helper.assertTrue(secondSource != null, "Expected second BE to have an OriginSource");
            helper.assertTrue(
                    AscensionOriginSourceHelper.hasEcsEntity(secondSource, condA),
                    "Expected restored second BE to preserve cond_a from dropped ItemStack");
            helper.succeed();
        });
    }

    public static void testBlockEntityDetachOnRemoval(GameTestHelper helper) {
        Identifier blockId = AscensionCraft.prefix("test_spirit_pedestal");
        Block block = BuiltInRegistries.BLOCK.getValue(blockId);

        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, block.defaultBlockState());

        EcsBlockEntity ecsBe = helper.getBlockEntity(pos, EcsBlockEntity.class);
        OriginSource source = AscensionOriginSourceHelper.getBlockEntitySource(ecsBe);
        helper.assertTrue(source != null && source.isAttachedToBlockEntity(ecsBe), "Initially attached");

        helper.setBlock(pos, Blocks.AIR.defaultBlockState());
        helper.assertFalse(
                source.isAttachedToBlockEntity(ecsBe),
                "Expected OriginSource to detach from EcsBlockEntity when removed");

        helper.succeed();
    }
}
