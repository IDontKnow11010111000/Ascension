package net.zic.ascension.impl.core.system;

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
import net.zic.ascension.common.item.geckolibblockitems.AlchemyFurnaceItem;
import net.zic.ascension.common.item.weapons.ChakramTier;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import org.jspecify.annotations.NullMarked;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.impl.core.component.*;
import net.zic.ascension.impl.core.component.item.ItemComponent;

import java.util.Optional;

/**
 * The system which handles registering block/item models
 */
public class ModelRegistrationSystem {

    /**
     * For one ModelComponent, runs the mentioned systems. Which component
     * this is (if there are several) is unspecified. Don't do that, put it all into
     * one
     */
    public static void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        EcsRegistries.ECS_ENTITY_REGISTRY.listElements().forEach(source -> {
            Optional<ModelComponent> modelComponent = source.getDelegate().value()
                    .getComponent(ModelComponent.class, AscensionCraft.prefix("model"));
            Optional<ItemComponent> itemComponent = source.getDelegate().value()
                    .getComponent(ItemComponent.class, AscensionCraft.prefix("model"));
            /*
             * TODO: these
             * Optional<BlockComponent> itemComponent = source.getDelegate().value()
             * .getComponent(BlockComponent.class);
             * Optional<EntityComponent> itemComponent = source.getDelegate().value()
             * .getComponent(EntityComponent.class);
             */

            if (modelComponent.isPresent() && itemComponent.isPresent()) {
                Item item = BaseItemSystem.getItems().get(EcsRegistries.ECS_ENTITY_REGISTRY.getKey(source.value()))
                        .get();

                Item tabletTexture = ModItems.TABLET_OF_DESTRUCTION_HUMAN.get();

                itemModels.generateFlatItem(item, tabletTexture, ModelTemplates.FLAT_ITEM);
            }
        });
    }
}
