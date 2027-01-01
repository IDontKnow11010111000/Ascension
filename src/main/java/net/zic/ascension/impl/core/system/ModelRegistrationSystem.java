package net.zic.ascension.impl.core.system;

import com.geckolib.renderer.internal.GeckolibItemSpecialRenderer;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.color.item.ItemTintSources;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.impl.core.component.ModelComponent;
import net.zic.ascension.impl.core.component.block.BlockComponent;
import net.zic.ascension.impl.core.component.item.ItemComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ModelRegistrationSystem {
    private ModelRegistrationSystem() {
    }

    public static void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        EcsRegistries.FINALIZED_ENTITIES.forEach((entityId, entity) -> {
            Optional<ModelComponent> modelOpt = entity.getComponent(ModelComponent.class,
                    ModelComponent.getIdentifier());
            if (modelOpt.isEmpty()) {
                return;
            }

            Optional<BlockComponent> blockOpt = entity.getComponent(BlockComponent.class,
                    BlockComponent.getIdentifier());
            Optional<ItemComponent> itemOpt = entity.getComponent(ItemComponent.class, ItemComponent.getIdentifier());
            if (blockOpt.isEmpty() && itemOpt.isEmpty()) {
                return;
            }

            ModelComponent modelComp = modelOpt.get();
            String namespace = entityId.getNamespace();

            Block block = blockOpt
                    .map(b -> BuiltInRegistries.BLOCK
                            .getValue(Identifier.fromNamespaceAndPath(namespace, b.getBlockName())))
                    .orElse(Blocks.AIR);

            Optional<String> resolvedItemName = itemOpt.map(ItemComponent::getItemName)
                    .or(() -> blockOpt.filter(BlockComponent::hasItem).map(BlockComponent::getBlockName));

            Item item = resolvedItemName
                    .map(name -> BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(namespace, name)))
                    .orElse(Items.AIR);

            if (block != Blocks.AIR) {
                registerEcsBlockAndItemModel(blockModels, itemModels, block, item, modelComp);
            } else if (item != Items.AIR) {
                registerEcsItemModel(itemModels, item, modelComp);
            }
        });
    }

    private static Material mat(Identifier id) {
        return new Material(id);
    }

    private static void registerEcsBlockAndItemModel(
            BlockModelGenerators blockModels,
            ItemModelGenerators itemModels,
            Block block,
            Item item,
            ModelComponent modelComp) {
        if (modelComp.getKind() == ModelComponent.ModelKind.GECKOLIB) {
            Material particleMat = mat(
                    resolveTex(modelComp, "particle", TextureMapping.getBlockTexture(block).sprite()));
            Identifier particleModel = ModelTemplates.PARTICLE_ONLY.create(
                    block,
                    TextureMapping.particle(particleMat),
                    blockModels.modelOutput);
            blockModels.blockStateOutput.accept(
                    MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(particleModel)));
            if (item != Items.AIR) {
                itemModels.itemModelOutput.accept(item, buildGeckoLibItemModel(modelComp));
            }
            return;
        }

        if (modelComp.getKind() == ModelComponent.ModelKind.CUSTOM) {
            Identifier targetModel = modelComp.getCustomModel()
                    .orElseGet(() -> ModelLocationUtils.getModelLocation(block));
            blockModels.blockStateOutput.accept(
                    MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(targetModel)));
            if (item != Items.AIR) {
                itemModels.itemModelOutput.accept(item, wrapWithTints(targetModel, modelComp));
            }
            return;
        }

        if (modelComp.getKind() == ModelComponent.ModelKind.FLAT) {
            blockModels.createTrivialCube(block);
            if (item != Items.AIR) {
                registerEcsItemModel(itemModels, item, modelComp);
            }
            return;
        }

        Block baseTexBlock = modelComp.getBaseTextureBlock()
                .map(BuiltInRegistries.BLOCK::getValue)
                .filter(b -> b != Blocks.AIR)
                .orElse(block);
        Identifier defaultAllId = resolveTex(modelComp, "all", TextureMapping.getBlockTexture(baseTexBlock).sprite());
        TextureMapping baseCubeMapping = TextureMapping.cube(mat(defaultAllId));

        switch (modelComp.getBlockShape()) {
            case CUBE -> {
                Identifier modelId = ModelTemplates.CUBE_ALL.create(block, baseCubeMapping, blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(modelId)));
                acceptBlockItem(itemModels, item, modelId, modelComp);
            }
            case TINTED_CUBE -> {
                ModelTemplate tintedCube = new ModelTemplate(
                        Optional.of(Identifier.withDefaultNamespace("block/cube_all")),
                        Optional.empty(),
                        TextureSlot.ALL);
                Identifier modelId = tintedCube.create(block, baseCubeMapping, blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(modelId)));
                acceptBlockItem(itemModels, item, modelId, modelComp);
            }
            case CROSS -> {
                Material crossMat = mat(resolveTex(modelComp, "cross", TextureMapping.getBlockTexture(block).sprite()));
                Identifier modelId = ModelTemplates.CROSS.create(block, TextureMapping.cross(crossMat),
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(modelId)));
                registerFlatOrCustomBlockItem(itemModels, item, crossMat, modelComp);
            }
            case TINTED_CROSS -> {
                Material crossMat = mat(resolveTex(modelComp, "cross", TextureMapping.getBlockTexture(block).sprite()));
                Identifier modelId = ModelTemplates.TINTED_CROSS.create(block, TextureMapping.cross(crossMat),
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(modelId)));
                registerFlatOrCustomBlockItem(itemModels, item, crossMat, modelComp);
            }
            case CUBE_BOTTOM_TOP -> {
                TextureMapping mapping = new TextureMapping()
                        .put(TextureSlot.SIDE,
                                mat(resolveTex(modelComp, "side",
                                        TextureMapping.getBlockTexture(block, "_side").sprite())))
                        .put(TextureSlot.TOP,
                                mat(resolveTex(modelComp, "top",
                                        TextureMapping.getBlockTexture(block, "_top").sprite())))
                        .put(TextureSlot.BOTTOM, mat(resolveTex(modelComp, "bottom",
                                TextureMapping.getBlockTexture(block, "_bottom").sprite())));
                Identifier modelId = ModelTemplates.CUBE_BOTTOM_TOP.create(block, mapping, blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(modelId)));
                acceptBlockItem(itemModels, item, modelId, modelComp);
            }
            case CUBE_COLUMN -> {
                TextureMapping mapping = TextureMapping.column(
                        mat(resolveTex(modelComp, "side", TextureMapping.getBlockTexture(block, "_side").sprite())),
                        mat(resolveTex(modelComp, "end", TextureMapping.getBlockTexture(block, "_top").sprite())));
                Identifier modelId = ModelTemplates.CUBE_COLUMN.create(block, mapping, blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(modelId)));
                acceptBlockItem(itemModels, item, modelId, modelComp);
            }
            case PILLAR -> {
                TextureMapping mapping = TextureMapping.column(
                        mat(resolveTex(modelComp, "side", TextureMapping.getBlockTexture(block).sprite())),
                        mat(resolveTex(modelComp, "end", TextureMapping.getBlockTexture(block, "_top").sprite())));
                Identifier vertical = ModelTemplates.CUBE_COLUMN.create(block, mapping, blockModels.modelOutput);
                Identifier horizontal = ModelTemplates.CUBE_COLUMN_HORIZONTAL.create(block, mapping,
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        BlockModelGenerators.createRotatedPillarWithHorizontalVariant(
                                block,
                                BlockModelGenerators.plainVariant(vertical),
                                BlockModelGenerators.plainVariant(horizontal)));
                acceptBlockItem(itemModels, item, vertical, modelComp);
            }
            case HORIZONTAL_FACING -> {
                TextureMapping mapping = new TextureMapping()
                        .put(TextureSlot.FRONT,
                                mat(resolveTex(modelComp, "front",
                                        TextureMapping.getBlockTexture(block, "_front").sprite())))
                        .put(TextureSlot.SIDE,
                                mat(resolveTex(modelComp, "side",
                                        TextureMapping.getBlockTexture(block, "_side").sprite())))
                        .put(TextureSlot.TOP, mat(
                                resolveTex(modelComp, "top", TextureMapping.getBlockTexture(block, "_top").sprite())));
                Identifier modelId = ModelTemplates.CUBE_ORIENTABLE.create(block, mapping, blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(modelId))
                                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
                acceptBlockItem(itemModels, item, modelId, modelComp);
            }
            case FACING -> {
                TextureMapping mapping = new TextureMapping()
                        .put(TextureSlot.FRONT,
                                mat(resolveTex(modelComp, "front",
                                        TextureMapping.getBlockTexture(block, "_front").sprite())))
                        .put(TextureSlot.SIDE,
                                mat(resolveTex(modelComp, "side",
                                        TextureMapping.getBlockTexture(block, "_side").sprite())))
                        .put(TextureSlot.TOP, mat(
                                resolveTex(modelComp, "top", TextureMapping.getBlockTexture(block, "_top").sprite())));
                Identifier modelId = ModelTemplates.CUBE_ORIENTABLE.create(block, mapping, blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(modelId))
                                .with(BlockModelGenerators.ROTATION_FACING));
                acceptBlockItem(itemModels, item, modelId, modelComp);
            }
            case STAIRS -> {
                Identifier inner = ModelTemplates.STAIRS_INNER.create(block, baseCubeMapping, blockModels.modelOutput);
                Identifier straight = ModelTemplates.STAIRS_STRAIGHT.create(block, baseCubeMapping,
                        blockModels.modelOutput);
                Identifier outer = ModelTemplates.STAIRS_OUTER.create(block, baseCubeMapping, blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        BlockModelGenerators.createStairs(
                                block,
                                BlockModelGenerators.plainVariant(inner),
                                BlockModelGenerators.plainVariant(straight),
                                BlockModelGenerators.plainVariant(outer)));
                acceptBlockItem(itemModels, item, straight, modelComp);
            }
            case SLAB -> {
                Identifier bottom = ModelTemplates.SLAB_BOTTOM.create(block, baseCubeMapping, blockModels.modelOutput);
                Identifier top = ModelTemplates.SLAB_TOP.create(block, baseCubeMapping, blockModels.modelOutput);
                Identifier full = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_double", baseCubeMapping,
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        BlockModelGenerators.createSlab(
                                block,
                                BlockModelGenerators.plainVariant(bottom),
                                BlockModelGenerators.plainVariant(top),
                                BlockModelGenerators.plainVariant(full)));
                acceptBlockItem(itemModels, item, bottom, modelComp);
            }
            case WALL -> {
                TextureMapping wallMapping = new TextureMapping().put(TextureSlot.WALL, mat(defaultAllId));
                Identifier post = ModelTemplates.WALL_POST.create(block, wallMapping, blockModels.modelOutput);
                Identifier lowSide = ModelTemplates.WALL_LOW_SIDE.create(block, wallMapping, blockModels.modelOutput);
                Identifier tallSide = ModelTemplates.WALL_TALL_SIDE.create(block, wallMapping, blockModels.modelOutput);
                Identifier inventory = ModelTemplates.WALL_INVENTORY.create(block, wallMapping,
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        BlockModelGenerators.createWall(
                                block,
                                BlockModelGenerators.plainVariant(post),
                                BlockModelGenerators.plainVariant(lowSide),
                                BlockModelGenerators.plainVariant(tallSide)));
                acceptBlockItem(itemModels, item, inventory, modelComp);
            }
            case FENCE -> {
                TextureMapping fenceMapping = new TextureMapping().put(TextureSlot.TEXTURE, mat(defaultAllId));
                Identifier post = ModelTemplates.FENCE_POST.create(block, fenceMapping, blockModels.modelOutput);
                Identifier side = ModelTemplates.FENCE_SIDE.create(block, fenceMapping, blockModels.modelOutput);
                Identifier inventory = ModelTemplates.FENCE_INVENTORY.create(block, fenceMapping,
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        BlockModelGenerators.createFence(
                                block,
                                BlockModelGenerators.plainVariant(post),
                                BlockModelGenerators.plainVariant(side)));
                acceptBlockItem(itemModels, item, inventory, modelComp);
            }
            case FENCE_GATE -> {
                TextureMapping gateMapping = new TextureMapping().put(TextureSlot.TEXTURE, mat(defaultAllId));
                Identifier open = ModelTemplates.FENCE_GATE_OPEN.create(block, gateMapping, blockModels.modelOutput);
                Identifier closed = ModelTemplates.FENCE_GATE_CLOSED.create(block, gateMapping,
                        blockModels.modelOutput);
                Identifier wallOpen = ModelTemplates.FENCE_GATE_WALL_OPEN.create(block, gateMapping,
                        blockModels.modelOutput);
                Identifier wallClosed = ModelTemplates.FENCE_GATE_WALL_CLOSED.create(block, gateMapping,
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        BlockModelGenerators.createFenceGate(
                                block,
                                BlockModelGenerators.plainVariant(open),
                                BlockModelGenerators.plainVariant(closed),
                                BlockModelGenerators.plainVariant(wallOpen),
                                BlockModelGenerators.plainVariant(wallClosed),
                                true));
                acceptBlockItem(itemModels, item, closed, modelComp);
            }
            case DOOR -> {
                blockModels.createDoor(block);
                if (item != Items.AIR && modelComp.getRawTints().isPresent()) {
                    itemModels.itemModelOutput.accept(item,
                            wrapWithTints(ModelLocationUtils.getModelLocation(item), modelComp));
                }
            }
            case TRAPDOOR -> {
                blockModels.createOrientableTrapdoor(block);
                acceptBlockItem(itemModels, item, ModelLocationUtils.getModelLocation(block, "_bottom"), modelComp);
            }
            case BUTTON -> {
                Identifier unpressed = ModelTemplates.BUTTON.create(block, baseCubeMapping, blockModels.modelOutput);
                Identifier pressed = ModelTemplates.BUTTON_PRESSED.create(block, baseCubeMapping,
                        blockModels.modelOutput);
                Identifier inventory = ModelTemplates.BUTTON_INVENTORY.create(block, baseCubeMapping,
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        BlockModelGenerators.createButton(
                                block,
                                BlockModelGenerators.plainVariant(unpressed),
                                BlockModelGenerators.plainVariant(pressed)));
                acceptBlockItem(itemModels, item, inventory, modelComp);
            }
            case PRESSURE_PLATE -> {
                Identifier up = ModelTemplates.PRESSURE_PLATE_UP.create(block, baseCubeMapping,
                        blockModels.modelOutput);
                Identifier down = ModelTemplates.PRESSURE_PLATE_DOWN.create(block, baseCubeMapping,
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        BlockModelGenerators.createPressurePlate(
                                block,
                                BlockModelGenerators.plainVariant(up),
                                BlockModelGenerators.plainVariant(down)));
                acceptBlockItem(itemModels, item, up, modelComp);
            }
            case CROP -> generateIntStageBlock(blockModels, itemModels, block, item, modelComp, false);
            case TINTED_CROP -> generateIntStageBlock(blockModels, itemModels, block, item, modelComp, true);
            case LIT_TOGGLE -> {
                BooleanProperty boolProp = findBooleanProperty(block, modelComp.getStateProperty().orElse("lit"));
                Material offMat = mat(resolveTex(modelComp, "off", TextureMapping.getBlockTexture(block).sprite()));
                Material onMat = mat(
                        resolveTex(modelComp, "on", TextureMapping.getBlockTexture(block, "_on").sprite()));
                Identifier offModel = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(offMat),
                        blockModels.modelOutput);
                Identifier onModel = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_on", TextureMapping.cube(onMat),
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        MultiVariantGenerator.dispatch(block)
                                .with(BlockModelGenerators.createBooleanModelDispatch(
                                        boolProp,
                                        BlockModelGenerators.plainVariant(onModel),
                                        BlockModelGenerators.plainVariant(offModel))));
                acceptBlockItem(itemModels, item, offModel, modelComp);
            }
            case MULTIPART_CONNECTIONS -> {
                Material coreMat = mat(resolveTex(modelComp, "core", defaultAllId));
                Material armMat = mat(resolveTex(modelComp, "arm", defaultAllId));
                Identifier coreModel = ModelTemplates.PARTICLE_ONLY.createWithSuffix(block, "_core",
                        TextureMapping.particle(coreMat), blockModels.modelOutput);
                TextureMapping armMapping = new TextureMapping().put(TextureSlot.TEXTURE, armMat);
                Identifier armModel = ModelTemplates.FENCE_SIDE.createWithSuffix(block, "_arm", armMapping,
                        blockModels.modelOutput);
                MultiPartGenerator multiPart = MultiPartGenerator.multiPart(block)
                        .with(BlockModelGenerators.plainVariant(coreModel));
                Map<Direction, BooleanProperty> dirs = Map.of(
                        Direction.NORTH, BlockStateProperties.NORTH,
                        Direction.EAST, BlockStateProperties.EAST,
                        Direction.SOUTH, BlockStateProperties.SOUTH,
                        Direction.WEST, BlockStateProperties.WEST);
                dirs.forEach((dir, prop) -> {
                    if (block.getStateDefinition().getProperties().contains(prop)) {
                        VariantMutator rot = switch (dir) {
                            case EAST -> BlockModelGenerators.Y_ROT_90;
                            case SOUTH -> BlockModelGenerators.Y_ROT_180;
                            case WEST -> BlockModelGenerators.Y_ROT_270;
                            default -> BlockModelGenerators.NOP;
                        };
                        multiPart.with(
                                new ConditionBuilder().term(prop, true),
                                BlockModelGenerators.plainVariant(armModel).with(rot));
                    }
                });
                blockModels.blockStateOutput.accept(multiPart);
                acceptBlockItem(itemModels, item, coreModel, modelComp);
            }
            case PARTICLE_ONLY -> {
                Material particleMat = mat(resolveTex(modelComp, "particle", defaultAllId));
                Identifier particleModel = ModelTemplates.PARTICLE_ONLY.create(
                        block,
                        TextureMapping.particle(particleMat),
                        blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                        MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(particleModel)));
                acceptBlockItem(itemModels, item, particleModel, modelComp);
            }
        }
    }

    private static void generateIntStageBlock(
            BlockModelGenerators blockModels,
            ItemModelGenerators itemModels,
            Block block,
            Item item,
            ModelComponent modelComp,
            boolean tintedCross) {
        IntegerProperty ageProp = findIntegerProperty(block, modelComp.getStateProperty().orElse("age"));
        int maxStage = Math.min(
                modelComp.getMaxStage(),
                ageProp.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(7));
        PropertyDispatch.C1<MultiVariant, Integer> dispatch = PropertyDispatch.initial(ageProp);
        Identifier lastStageModel = null;
        for (int stage : ageProp.getPossibleValues()) {
            int clampedStage = Math.min(stage, maxStage);
            Material stageMat = mat(resolveTex(
                    modelComp,
                    "stage" + clampedStage,
                    TextureMapping.getBlockTexture(block, "_stage" + clampedStage).sprite()));
            Identifier stageModel = tintedCross
                    ? ModelTemplates.TINTED_CROSS.createWithSuffix(block, "_stage" + clampedStage,
                            TextureMapping.cross(stageMat), blockModels.modelOutput)
                    : ModelTemplates.CROP.createWithSuffix(block, "_stage" + clampedStage,
                            TextureMapping.crop(stageMat), blockModels.modelOutput);
            dispatch.select(stage, BlockModelGenerators.plainVariant(stageModel));
            lastStageModel = stageModel;
        }
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        if (item != Items.AIR && lastStageModel != null) {
            registerFlatOrCustomBlockItem(itemModels, item, TextureMapping.getItemTexture(item), modelComp);
        }
    }

    private static void registerEcsItemModel(ItemModelGenerators itemModels, Item item, ModelComponent modelComp) {
        if (modelComp.getKind() == ModelComponent.ModelKind.GECKOLIB) {
            itemModels.itemModelOutput.accept(item, buildGeckoLibItemModel(modelComp));
            return;
        }
        Identifier resolvedModelId;
        if (modelComp.getKind() == ModelComponent.ModelKind.CUSTOM && modelComp.getCustomModel().isPresent()) {
            resolvedModelId = modelComp.getCustomModel().get();
        } else if (modelComp.getLayers().isPresent() && !modelComp.getLayers().get().isEmpty()) {
            List<Identifier> layers = modelComp.getLayers().get();
            TextureSlot[] slots = new TextureSlot[layers.size()];
            TextureMapping mapping = new TextureMapping();
            for (int i = 0; i < layers.size(); i++) {
                slots[i] = TextureSlot.create("layer" + i);
                mapping.put(slots[i], mat(layers.get(i)));
            }
            Identifier parent = modelComp.isHandheld()
                    ? Identifier.withDefaultNamespace("item/handheld")
                    : Identifier.withDefaultNamespace("item/generated");
            ModelTemplate template = new ModelTemplate(Optional.of(parent), Optional.empty(), slots);
            resolvedModelId = template.create(ModelLocationUtils.getModelLocation(item), mapping,
                    itemModels.modelOutput);
        } else {
            ModelTemplate template = modelComp.isHandheld()
                    ? ModelTemplates.FLAT_HANDHELD_ITEM
                    : ModelTemplates.FLAT_ITEM;
            resolvedModelId = template.create(
                    ModelLocationUtils.getModelLocation(item),
                    TextureMapping.layer0(item),
                    itemModels.modelOutput);
        }
        itemModels.itemModelOutput.accept(item, wrapWithTints(resolvedModelId, modelComp));
    }

    private static void registerFlatOrCustomBlockItem(
            ItemModelGenerators itemModels,
            Item item,
            Material defaultLayer0,
            ModelComponent modelComp) {
        if (item == Items.AIR) {
            return;
        }
        if (modelComp.getCustomModel().isPresent()) {
            itemModels.itemModelOutput.accept(item, wrapWithTints(modelComp.getCustomModel().get(), modelComp));
            return;
        }
        Material layer0 = modelComp.getTextures().containsKey("item")
                ? mat(modelComp.getTextures().get("item"))
                : defaultLayer0;
        Identifier itemModelId = ModelTemplates.FLAT_ITEM.create(
                ModelLocationUtils.getModelLocation(item),
                TextureMapping.layer0(layer0),
                itemModels.modelOutput);
        itemModels.itemModelOutput.accept(item, wrapWithTints(itemModelId, modelComp));
    }

    private static void acceptBlockItem(ItemModelGenerators itemModels, Item item, Identifier modelId,
            ModelComponent modelComp) {
        if (item != Items.AIR) {
            itemModels.itemModelOutput.accept(item, wrapWithTints(modelId, modelComp));
        }
    }

    private static Identifier resolveTex(ModelComponent comp, String key, Identifier fallback) {
        return comp.getTextures().getOrDefault(key, fallback);
    }

    private static IntegerProperty findIntegerProperty(Block block, String name) {
        Property<?> prop = block.getStateDefinition().getProperty(name);
        if (prop instanceof IntegerProperty intProp) {
            return intProp;
        }
        return BlockStateProperties.AGE_7;
    }

    private static BooleanProperty findBooleanProperty(Block block, String name) {
        Property<?> prop = block.getStateDefinition().getProperty(name);
        if (prop instanceof BooleanProperty boolProp) {
            return boolProp;
        }
        return BlockStateProperties.LIT;
    }

    private static ItemModel.Unbaked buildGeckoLibItemModel(ModelComponent modelComp) {
        Identifier baseModel = modelComp.getCustomModel()
                .orElseGet(() -> Identifier.fromNamespaceAndPath("geckolib", "item/geckolib"));
        return new SpecialModelWrapper.Unbaked(
                baseModel,
                Optional.empty(),
                new GeckolibItemSpecialRenderer.Unbaked<>());
    }

    private static ItemModel.Unbaked wrapWithTints(Identifier modelId, ModelComponent modelComp) {
        List<ItemTintSource> tints = decodeTints(modelComp);
        if (tints.isEmpty()) {
            return ItemModelUtils.plainModel(modelId);
        }
        return ItemModelUtils.tintedModel(modelId, tints.toArray(ItemTintSource[]::new));
    }

    private static List<ItemTintSource> decodeTints(ModelComponent modelComp) {
        if (modelComp.getRawTints().isEmpty() || modelComp.getRawTints().get().isEmpty()) {
            return List.of();
        }
        List<ItemTintSource> decoded = new ArrayList<>();
        for (JsonElement raw : modelComp.getRawTints().get()) {
            ItemTintSources.CODEC.parse(JsonOps.INSTANCE, raw)
                    .resultOrPartial(err -> AscensionCraft.LOGGER
                            .error("Failed to decode ItemTintSource in ModelComponent: {}", err))
                    .ifPresent(decoded::add);
        }
        return decoded;
    }
}
