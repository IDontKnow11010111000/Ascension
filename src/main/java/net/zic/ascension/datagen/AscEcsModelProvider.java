package net.zic.ascension.datagen;

import net.neoforged.neoforge.registries.DeferredItem;
import com.geckolib.renderer.internal.GeckolibItemSpecialRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.color.item.Dye;
import net.minecraft.client.color.item.Constant;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.*;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.RangeSelectItemModel;
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.renderer.item.properties.numeric.Count;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngle;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngleState;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.client.alchemy.ProceduralPillTint;
import net.zic.ascension.common.blocks.ModBlocks;
import net.zic.ascension.common.blocks.crops.herbs.HerbCropBlock;
import net.zic.ascension.common.blocks.crops.herbs.LilyPadHerbCropBlock;
import net.zic.ascension.common.blocks.crops.herbs.PodHerbBlock;
import net.zic.ascension.common.blocks.custom.SpiritualStoneClusterBlock;
import net.zic.ascension.common.item.ModItems;
import net.zic.ascension.common.item.weapons.ChakramTier;
import net.zic.ascension.impl.core.system.BaseItemSystem;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import org.jspecify.annotations.NullMarked;

import java.util.Map;

@NullMarked
public class AscEcsModelProvider extends ModelProvider {
    private final Registry<EcsEntity> registry;

    public AscEcsModelProvider(PackOutput output, Registry<EcsEntity> registry) {
        super(output, AscensionCraft.MOD_ID);
        this.registry = registry;
    }

    @Override
    protected void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        // Items

        // TODO: check this might be called before the map is populated
        // which would be... "problematic".. I don't think so though
        Map<Identifier, DeferredItem<Item>> items = BaseItemSystem.getItems();

        for (Map.Entry<Identifier, DeferredItem<Item>> entry : items.entrySet()) {
            registry.get(entry.getKey());
            // TODO: using the entity, register the model
            // TODO: victory
        }

        // TODO: repeat with blockstates/etc.
    }

    private void qiCompassModel(ItemModelGenerators itemModels, Item item) {
        String itemPath = BuiltInRegistries.ITEM.getKey(item).getPath();
        Material face = new Material(AscensionCraft.prefix("item/compass/" + itemPath));
        ItemModel.Unbaked[] frames = new ItemModel.Unbaked[32];
        for (int frame = 0; frame < frames.length; frame++) {
            String suffix = frame < 10 ? "0" + frame : Integer.toString(frame);
            Identifier model = ModelTemplates.TWO_LAYERED_ITEM.create(
                    AscensionCraft.prefix("item/" + itemPath + "_" + suffix),
                    new TextureMapping().put(TextureSlot.LAYER0, face)
                            .put(TextureSlot.LAYER1,
                                    new Material(AscensionCraft.prefix("item/compass/needle_" + suffix))),
                    itemModels.modelOutput);
            frames[frame] = ItemModelUtils.plainModel(model);
        }

        RangeSelectItemModel.Entry[] entries = new RangeSelectItemModel.Entry[33];
        entries[0] = ItemModelUtils.override(frames[16], 0.0f);
        for (int i = 1; i <= 32; i++) {
            entries[i] = ItemModelUtils.override(frames[(16 + i) % 32], i - 0.5f);
        }
        itemModels.itemModelOutput.accept(item, ItemModelUtils.rangeSelect(
                new CompassAngle(true, CompassAngleState.CompassTarget.LODESTONE),
                32.0f, frames[16], entries));
    }

    @SuppressWarnings("SameParameterValue")
    private void stackCountItemModel(ItemModelGenerators itemModels, Item item, String fallbackSuffix,
            StackTier... tiers) {
        String itemPath = BuiltInRegistries.ITEM.getKey(item).getPath();
        ItemModel.Unbaked fallback = flatTierModel(itemModels, itemPath, fallbackSuffix);

        RangeSelectItemModel.Entry[] overrides = new RangeSelectItemModel.Entry[tiers.length];
        for (int i = 0; i < tiers.length; i++) {
            ItemModel.Unbaked tierModel = flatTierModel(itemModels, itemPath, tiers[i].suffix());
            overrides[i] = ItemModelUtils.override(tierModel, tiers[i].threshold());
        }

        itemModels.itemModelOutput.accept(item,
                ItemModelUtils.rangeSelect(new Count(false), 1.0f, fallback, overrides));
    }

    private ItemModel.Unbaked flatTierModel(ItemModelGenerators itemModels, String itemPath, String suffix) {
        Identifier model = ModelTemplates.FLAT_ITEM.create(
                Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/" + itemPath + suffix),
                TextureMapping.layer0(new Material(Identifier.fromNamespaceAndPath(
                        AscensionCraft.MOD_ID, "item/" + itemPath + suffix))),
                itemModels.modelOutput);
        return ItemModelUtils.plainModel(model);
    }

    private record StackTier(float threshold, String suffix) {
    }

    private void spiritualStoneClusterModel(BlockModelGenerators blockModels) {
        Block block = ModBlocks.SPIRITUAL_STONE_CLUSTER.get();
        Identifier model = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/spiritual_stone_cluster");
        MultiVariant base = BlockModelGenerators.plainVariant(model);

        blockModels.blockStateOutput.accept(
                MultiVariantGenerator.dispatch(block, base)
                        .with(PropertyDispatch.modify(SpiritualStoneClusterBlock.FACING)
                                .select(Direction.UP, BlockModelGenerators.NOP)
                                .select(Direction.DOWN, BlockModelGenerators.X_ROT_180)
                                .select(Direction.NORTH, BlockModelGenerators.X_ROT_90)
                                .select(Direction.SOUTH,
                                        BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_180))
                                .select(Direction.EAST,
                                        BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_90))
                                .select(Direction.WEST,
                                        BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_270))));

        blockModels.registerSimpleItemModel(block, model);
    }

    private void spiritualStoneClusterModel2(BlockModelGenerators blockModels) {
        Block block = ModBlocks.SPIRIT_STONE_CLUSTER.get();
        Identifier model = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/spiritual_stone_cluster");
        MultiVariant base = BlockModelGenerators.plainVariant(model);

        blockModels.blockStateOutput.accept(
                MultiVariantGenerator.dispatch(block, base)
                        .with(PropertyDispatch.modify(SpiritualStoneClusterBlock.FACING)
                                .select(Direction.UP, BlockModelGenerators.NOP)
                                .select(Direction.DOWN, BlockModelGenerators.X_ROT_180)
                                .select(Direction.NORTH, BlockModelGenerators.X_ROT_90)
                                .select(Direction.SOUTH,
                                        BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_180))
                                .select(Direction.EAST,
                                        BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_90))
                                .select(Direction.WEST,
                                        BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_270))));

        blockModels.registerSimpleItemModel(block, model);
    }

    private void podHerbModel(BlockModelGenerators blockModels, PodHerbBlock block, String texturePath) {
        int growthStages = block.definition().growthStages();
        Identifier[] stageModels = new Identifier[growthStages];

        for (int visualStage = 0; visualStage < growthStages; visualStage++) {
            stageModels[visualStage] = Identifier.fromNamespaceAndPath(
                    AscensionCraft.MOD_ID,
                    "block/herbs/" + texturePath + "_stage_" + visualStage);
        }

        MultiPartGenerator blockState = MultiPartGenerator.multiPart(block);

        for (int stage = 0; stage <= PodHerbBlock.MAX_STAGE; stage++) {
            int visualStage = Math.min(stage, block.definition().maxGrowthStage());
            MultiVariant base = BlockModelGenerators.plainVariant(stageModels[visualStage]);

            blockState.with(
                    BlockModelGenerators.condition()
                            .term(PodHerbBlock.STAGE, stage)
                            .term(PodHerbBlock.FACING, Direction.NORTH),
                    base);
            blockState.with(
                    BlockModelGenerators.condition()
                            .term(PodHerbBlock.STAGE, stage)
                            .term(PodHerbBlock.FACING, Direction.EAST),
                    base.with(BlockModelGenerators.Y_ROT_90));
            blockState.with(
                    BlockModelGenerators.condition()
                            .term(PodHerbBlock.STAGE, stage)
                            .term(PodHerbBlock.FACING, Direction.SOUTH),
                    base.with(BlockModelGenerators.Y_ROT_180));
            blockState.with(
                    BlockModelGenerators.condition()
                            .term(PodHerbBlock.STAGE, stage)
                            .term(PodHerbBlock.FACING, Direction.WEST),
                    base.with(BlockModelGenerators.Y_ROT_270));
        }

        blockModels.blockStateOutput.accept(blockState);

        blockModels.registerSimpleItemModel(block, stageModels[3]);
    }

    private void fermentingBarrelModel(BlockModelGenerators blockModels) {
        Block block = ModBlocks.FERMENTING_BARREL.get();
        String path = "block/fermenting_barrel";

        Material top = new Material(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, path + "_top"));
        Material bottom = new Material(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, path + "_bottom"));
        Material side = new Material(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, path + "_side"));

        TextureMapping textures = new TextureMapping()
                .put(TextureSlot.SIDE, side)
                .put(TextureSlot.TOP, top)
                .put(TextureSlot.BOTTOM, bottom);

        Identifier model = ModelTemplates.CUBE_BOTTOM_TOP.create(
                ModelLocationUtils.getModelLocation(block),
                textures,
                blockModels.modelOutput);

        MultiVariant baseVariant = BlockModelGenerators.plainVariant(model);

        blockModels.blockStateOutput.accept(
                MultiVariantGenerator.dispatch(block, baseVariant)
                        .with(PropertyDispatch.modify(DirectionalBlock.FACING)
                                .select(Direction.UP, BlockModelGenerators.NOP)
                                .select(Direction.DOWN, BlockModelGenerators.X_ROT_180)
                                .select(Direction.NORTH, BlockModelGenerators.X_ROT_90)
                                .select(Direction.SOUTH,
                                        BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_180))
                                .select(Direction.EAST,
                                        BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_90))
                                .select(Direction.WEST,
                                        BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_270))));

        blockModels.registerSimpleItemModel(block, model);
    }

    private void vanillaBlockModel(BlockModelGenerators blockModels, Block block, String vanillaModelPath) {
        Identifier model = Identifier.fromNamespaceAndPath("minecraft", vanillaModelPath);
        blockModels.blockStateOutput.accept(
                BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(model)));
        blockModels.registerSimpleItemModel(block, model);
    }

    private void cultivationSoilModel(BlockModelGenerators blockModels) {
        Block block = ModBlocks.CULTIVATION_SOIL.get();
        Identifier farmlandModel = Identifier.fromNamespaceAndPath("minecraft", "block/farmland");
        blockModels.blockStateOutput.accept(
                BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(farmlandModel)));
        blockModels.registerSimpleItemModel(block, farmlandModel);
    }

    private void lotusPadSupportModel(BlockModelGenerators blockModels) {
        Block block = ModBlocks.LOTUS_PAD_SUPPORT.get();
        Material lilyPadTexture = new Material(Identifier.fromNamespaceAndPath("minecraft", "block/lily_pad"));

        ModelTemplate template = ExtendedModelTemplateBuilder.builder()
                .requiredTextureSlot(TextureSlot.ALL)
                .ambientOcclusion(false)
                .element(element -> element
                        .from(1.0F, 15.0F, 1.0F)
                        .to(15.0F, 15.75F, 15.0F)
                        .face(Direction.DOWN, face -> face
                                .texture(TextureSlot.ALL)
                                .uvs(1.0F, 1.0F, 15.0F, 15.0F)
                                .tintindex(0))
                        .face(Direction.UP, face -> face
                                .texture(TextureSlot.ALL)
                                .uvs(1.0F, 1.0F, 15.0F, 15.0F)
                                .tintindex(0))
                        .face(Direction.NORTH, face -> face
                                .texture(TextureSlot.ALL)
                                .uvs(1.0F, 15.0F, 15.0F, 15.75F)
                                .tintindex(0))
                        .face(Direction.SOUTH, face -> face
                                .texture(TextureSlot.ALL)
                                .uvs(1.0F, 15.0F, 15.0F, 15.75F)
                                .tintindex(0))
                        .face(Direction.WEST, face -> face
                                .texture(TextureSlot.ALL)
                                .uvs(1.0F, 15.0F, 15.0F, 15.75F)
                                .tintindex(0))
                        .face(Direction.EAST, face -> face
                                .texture(TextureSlot.ALL)
                                .uvs(1.0F, 15.0F, 15.0F, 15.75F)
                                .tintindex(0)))
                .build();

        Identifier model = template.create(ModelLocationUtils.getModelLocation(block),
                TextureMapping.cube(lilyPadTexture), blockModels.modelOutput);
        blockModels.blockStateOutput
                .accept(BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(model)));
    }

    private void herbCutoutCropModel(BlockModelGenerators blockModels, HerbCropBlock block) {
        herbCutoutCropModel(blockModels, block, block.definition().id().getPath());
    }

    private void herbCutoutCropModel(BlockModelGenerators blockModels, HerbCropBlock block, String texturePath) {
        int growthStages = block.definition().growthStages();
        Identifier[] stageModels = new Identifier[growthStages];
        String herbPath = block.definition().id().getPath();

        for (int visualStage = 0; visualStage < growthStages; visualStage++) {
            Identifier model = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                    "block/herbs/" + herbPath + "_stage" + visualStage);
            Material texture = new Material(Identifier.fromNamespaceAndPath(
                    AscensionCraft.MOD_ID,
                    "block/herbs/" + texturePath + "_stage" + visualStage));
            stageModels[visualStage] = ModelTemplates.CROP.create(
                    model,
                    TextureMapping.crop(texture),
                    blockModels.modelOutput);
        }

        MultiPartGenerator blockState = MultiPartGenerator.multiPart(block);

        for (int stage = 0; stage <= HerbCropBlock.MAX_STAGE; stage++) {
            int visualStage = Math.min(stage, block.definition().maxGrowthStage());
            blockState.with(
                    BlockModelGenerators.condition().term(HerbCropBlock.STAGE, stage),
                    BlockModelGenerators.plainVariant(stageModels[visualStage]));
        }

        blockModels.blockStateOutput.accept(blockState);
    }

    @SuppressWarnings("SameParameterValue")
    private void lilyPadHerbCropModel(BlockModelGenerators blockModels, LilyPadHerbCropBlock block, String texturePath,
            String rareTexturePath) {
        int growthStages = block.definition().growthStages();
        Identifier[] stageModels = new Identifier[growthStages];
        String herbPath = block.definition().id().getPath();

        for (int visualStage = 0; visualStage < growthStages; visualStage++) {
            Identifier model = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                    "block/herbs/" + herbPath + "_stage" + visualStage);
            Material texture = new Material(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                    "block/herbs/" + texturePath + "_stage" + visualStage));
            stageModels[visualStage] = ModelTemplates.CROSS.create(model, TextureMapping.cross(texture),
                    blockModels.modelOutput);
        }

        int matureStage = block.definition().maxGrowthStage();
        Identifier rareModel = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                "block/herbs/" + rareTexturePath + "_stage" + matureStage);
        Material rareTexture = new Material(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                "block/herbs/" + rareTexturePath + "_stage" + matureStage));
        ModelTemplates.CROSS.create(rareModel, TextureMapping.cross(rareTexture), blockModels.modelOutput);

        MultiPartGenerator blockState = MultiPartGenerator.multiPart(block);

        for (int stage = 0; stage <= HerbCropBlock.MAX_STAGE; stage++) {
            int visualStage = Math.min(stage, matureStage);

            blockState.with(
                    BlockModelGenerators.condition().term(HerbCropBlock.STAGE, stage)
                            .term(LilyPadHerbCropBlock.RARE_VARIANT, false),
                    BlockModelGenerators.plainVariant(stageModels[visualStage]));
            blockState.with(
                    BlockModelGenerators.condition().term(HerbCropBlock.STAGE, stage)
                            .term(LilyPadHerbCropBlock.RARE_VARIANT, true),
                    BlockModelGenerators.plainVariant(stage >= matureStage ? rareModel : stageModels[visualStage]));
        }

        blockModels.blockStateOutput.accept(blockState);
    }

    private void scytheHandheldModel(ItemModelGenerators itemModels) {
        ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.fromNamespaceAndPath("minecraft", "item/generated"))
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, transform -> transform
                        .rotation(0, -90, -3)
                        .translation(0, 5.71F, 9.61F)
                        .scale(1.2F, 1.2F, 1))
                .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, transform -> transform
                        .rotation(0, 90, 3)
                        .translation(0, 5.71F, 9.61F)
                        .scale(1.2F, 1.2F, 1))
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, transform -> transform
                        .rotation(-8, -65, 30)
                        .translation(1.52F, 3.39F, -3.38F)
                        .scale(1.1F, 1.1F, 0.68F))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, transform -> transform
                        .rotation(-8, 115, -30)
                        .translation(1.52F, 3.39F, -3.38F)
                        .scale(1.1F, 1.1F, 0.68F))
                .build()
                .create(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/handheld_scythe"),
                        new TextureMapping(), itemModels.modelOutput);
    }

    private void scytheModel(ItemModelGenerators itemModels, Item item) {
        String name = BuiltInRegistries.ITEM.getKey(item).getPath();
        Identifier model = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/" + name);
        ModelTemplate template = ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/handheld_scythe"))
                .requiredTextureSlot(TextureSlot.LAYER0)
                .build();
        template.create(model, new TextureMapping().put(TextureSlot.LAYER0,
                new Material(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/scythes/" + name))),
                itemModels.modelOutput);
        itemModels.itemModelOutput.accept(item, ItemModelUtils.plainModel(model),
                new ClientItem.Properties(true, false, 1.95F));
    }

    private void chakram3dModel(ItemModelGenerators itemModels, ChakramTier tier) {
        String itemPath = tier.itemName(); // e.g. "copper_chakram"
        Identifier modelId = Identifier.fromNamespaceAndPath(
                AscensionCraft.MOD_ID, "item/" + itemPath + "_3d");
        Identifier parentId = Identifier.fromNamespaceAndPath(
                AscensionCraft.MOD_ID, "item/chakram_3d");
        Material discTexture = new Material(Identifier.fromNamespaceAndPath(
                AscensionCraft.MOD_ID, "item/" + itemPath));

        ModelTemplate template = ExtendedModelTemplateBuilder.builder()
                .parent(parentId)
                .requiredTextureSlot(TextureSlot.LAYER0)
                .build();

        template.create(
                modelId,
                new TextureMapping().put(TextureSlot.LAYER0, discTexture),
                itemModels.modelOutput);
    }

    private void proceduralPillModel(ItemModelGenerators itemModels, Item item) {
        Identifier model = ModelTemplates.TWO_LAYERED_ITEM.create(
                ModelLocationUtils.getModelLocation(item),
                new TextureMapping()
                        .put(TextureSlot.LAYER0,
                                new Material(AscensionCraft.prefix("item/pills/procedural_pill_paper")))
                        .put(TextureSlot.LAYER1,
                                new Material(AscensionCraft.prefix("item/pills/procedural_pill_overlay"))),
                itemModels.modelOutput);
        itemModels.itemModelOutput.accept(item, ItemModelUtils.tintedModel(model,
                new Constant(0xFFFFFF), new ProceduralPillTint()));
    }

    private void pillItemModel(ItemModelGenerators itemModels, Item item, String texturePath) {
        Identifier model = ModelTemplates.FLAT_ITEM.create(
                ModelLocationUtils.getModelLocation(item),
                TextureMapping.layer0(new Material(Identifier.fromNamespaceAndPath(
                        AscensionCraft.MOD_ID,
                        "item/pills/" + texturePath))),
                itemModels.modelOutput);
        itemModels.itemModelOutput.accept(item, ItemModelUtils.plainModel(model));
    }

    private void herbItemModel(ItemModelGenerators itemModels, Item item) {
        herbItemModel(itemModels, item, BuiltInRegistries.ITEM.getKey(item).getPath());
    }

    private void herbItemModel(ItemModelGenerators itemModels, Item item, String texturePath) {
        Identifier model = ModelTemplates.FLAT_ITEM.create(
                ModelLocationUtils.getModelLocation(item),
                TextureMapping.layer0(new Material(Identifier.fromNamespaceAndPath(
                        AscensionCraft.MOD_ID,
                        "item/herbs/" + texturePath))),
                itemModels.modelOutput);
        itemModels.itemModelOutput.accept(item, ItemModelUtils.plainModel(model));
    }

    private void herbBlockModelRotated(BlockModelGenerators blockModels, Block block) {
        Identifier model = herbBlockLocation(block);
        blockModels.blockStateOutput.accept(
                MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                        .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blockModels.registerSimpleItemModel(block, model);
    }

    private Identifier herbBlockLocation(Block block) {
        String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/herbs/" + name);
    }
}
