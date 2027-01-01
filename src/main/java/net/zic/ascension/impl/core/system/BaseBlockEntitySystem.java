package net.zic.ascension.impl.core.system;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.common.blocks.EcsBlockEntity;
import net.zic.ascension.impl.core.component.block.BlockEntityComponent;

import java.util.Optional;

public class BaseBlockEntitySystem {

    public void onLoad(EcsBlockEntity blockEntity) {
        OriginSource source = blockEntity.getOriginSource();
        Optional<EcsEntity> entityOpt = resolveEntity(blockEntity);
        if (entityOpt.isEmpty()) {
            return;
        }
        // Dispatch on-load block entity components here (e.g. initial stats, listeners,
        // or aura setup)
    }

    public void onRemoved(EcsBlockEntity blockEntity) {
        OriginSource source = AscensionOriginSourceHelper.getBlockEntitySource(blockEntity);
        if (source == null) {
            return;
        }
        // Dispatch cleanup components before OriginSource detaches
    }

    public InteractionResult onUse(
            EcsBlockEntity blockEntity,
            Level level,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        Optional<EcsEntity> entityOpt = resolveEntity(blockEntity);
        if (entityOpt.isEmpty()) {
            return InteractionResult.PASS;
        }
        // Dispatch interactive block components here (e.g. open GUI, refine pills,
        // channel Qi)
        return InteractionResult.PASS;
    }

    public void onServerTick(Level level, BlockPos pos, BlockState state, EcsBlockEntity blockEntity) {
        Optional<EcsEntity> entityOpt = resolveEntity(blockEntity);
        if (entityOpt.isEmpty()) {
            return;
        }
        int interval = entityOpt.get()
                .getComponent(BlockEntityComponent.class, BlockEntityComponent.getIdentifier())
                .map(BlockEntityComponent::getTickInterval)
                .orElse(1);
        if (interval > 1 && Math.floorMod(level.getGameTime() + pos.hashCode(), interval) != 0) {
            return;
        }
        // Dispatch periodic server-side block entity components here
    }

    public void onClientTick(Level level, BlockPos pos, BlockState state, EcsBlockEntity blockEntity) {
        // Dispatch client-side particle / visual components here
    }

    private Optional<EcsEntity> resolveEntity(EcsBlockEntity blockEntity) {
        Identifier id = blockEntity.getEcsEntityId();
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(EcsRegistries.FINALIZED_ENTITIES.get(id));
    }
}
