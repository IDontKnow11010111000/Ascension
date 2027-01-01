package net.zic.ascension.client.color.block;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.impl.core.component.ModelComponent;
import net.zic.ascension.impl.core.component.block.BlockComponent;
import net.zic.ascension.impl.core.component.item.ItemComponent;

import java.util.List;
import java.util.Optional;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID, value = Dist.CLIENT)
public final class AscensionBlockColors {
    private AscensionBlockColors() {
    }

    @SubscribeEvent
    public static void registerBlockColors(RegisterColorHandlersEvent.BlockTintSources event) {
        BlockTintSources.bootstrap();

        EcsRegistries.FINALIZED_ENTITIES.forEach((entityId, holder) -> {
            EcsEntity entity = holder;
            Optional<ModelComponent> modelOpt = entity.getComponent(ModelComponent.class,
                    ModelComponent.getIdentifier());
            if (modelOpt.isEmpty()) {
                return;
            }

            ModelComponent modelComp = modelOpt.get();
            if (modelComp.getKind() != ModelComponent.ModelKind.BLOCK) {
                return;
            }

            List<JsonElement> rawBlockTints = modelComp.getRawBlockTints()
                    .or(modelComp::getRawTints)
                    .orElse(List.of());
            if (rawBlockTints.isEmpty()) {
                return;
            }

            Optional<String> blockNameOpt = entity.getComponent(BlockComponent.class, BlockComponent.getIdentifier())
                    .map(BlockComponent::getBlockName)
                    .or(() -> entity.getComponent(ItemComponent.class, ItemComponent.getIdentifier())
                            .map(ItemComponent::getItemName));
            if (blockNameOpt.isEmpty()) {
                return;
            }

            Identifier registryId = Identifier.fromNamespaceAndPath(entityId.getNamespace(), blockNameOpt.get());
            Block block = BuiltInRegistries.BLOCK.getValue(registryId);
            if (block == Blocks.AIR) {
                return;
            }

            List<net.minecraft.client.color.block.BlockTintSource> vanillaSources = rawBlockTints.stream()
                    .map(el -> BlockTintSources.CODEC.parse(JsonOps.INSTANCE, el)
                            .resultOrPartial(err -> AscensionCraft.LOGGER.error(
                                    "Failed to decode BlockTintSource on {}: {}", entityId, err))
                            .orElse(null)).<net.minecraft.client.color.block.BlockTintSource>map(
                                    src -> src == null ? null : new VanillaBlockTintAdapter(src))
                    .toList();

            event.register(vanillaSources, block);
        });
    }

    private record VanillaBlockTintAdapter(BlockTintSource delegate)
            implements net.minecraft.client.color.block.BlockTintSource {

        @Override
        public int color(BlockState state) {
            return delegate.calculate(state, null, null);
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            return delegate.calculate(state, level, pos);
        }
    }
}
