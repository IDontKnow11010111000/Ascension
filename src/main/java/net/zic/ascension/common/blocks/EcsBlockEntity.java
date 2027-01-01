package net.zic.ascension.common.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.system.AscensionSystems;

public class EcsBlockEntity extends BlockEntity {
    private final Identifier ecsEntityId;

    public EcsBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, Identifier ecsEntityId) {
        super(type, pos, state);
        this.ecsEntityId = ecsEntityId;
        AscensionOriginSourceHelper.getOrCreateBlockEntitySource(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        OriginSource source = AscensionOriginSourceHelper.getOrCreateBlockEntitySource(this);
        if (this.level != null && !this.level.isClientSide() && ecsEntityId != null
                && !AscensionOriginSourceHelper.hasEcsEntity(source, ecsEntityId)) {
            AscensionOriginSourceHelper.addEcsEntity(source, ecsEntityId);
        }
        AscensionSystems.BlockEntitySystems.BASE_BLOCK_ENTITY_SYSTEM.onLoad(this);
    }

    public Identifier getEcsEntityId() {
        return ecsEntityId;
    }

    public OriginSource getOriginSource() {
        return AscensionOriginSourceHelper.getOrCreateBlockEntitySource(this);
    }

    @Override
    public void setRemoved() {
        AscensionSystems.BlockEntitySystems.BASE_BLOCK_ENTITY_SYSTEM.onRemoved(this);
        OriginSource source = AscensionOriginSourceHelper.getBlockEntitySource(this);
        if (source != null) {
            source.detachFromBlockEntity(this);
        }
        super.setRemoved();
    }

    public InteractionResult use(Level level, Player player, InteractionHand hand, BlockHitResult hit) {
        return AscensionSystems.BlockEntitySystems.BASE_BLOCK_ENTITY_SYSTEM.onUse(this, level, player, hand, hit);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EcsBlockEntity blockEntity) {
        AscensionSystems.BlockEntitySystems.BASE_BLOCK_ENTITY_SYSTEM.onServerTick(level, pos, state, blockEntity);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, EcsBlockEntity blockEntity) {
        AscensionSystems.BlockEntitySystems.BASE_BLOCK_ENTITY_SYSTEM.onClientTick(level, pos, state, blockEntity);
    }
}
