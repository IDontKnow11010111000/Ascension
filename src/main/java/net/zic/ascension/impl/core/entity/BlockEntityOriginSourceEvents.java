package net.zic.ascension.impl.core.entity;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID)
public final class BlockEntityOriginSourceEvents {
    private BlockEntityOriginSourceEvents() {
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getChunk() instanceof LevelChunk levelChunk) {
            for (BlockEntity be : levelChunk.getBlockEntities().values()) {
                OriginSource source = AscensionOriginSourceHelper.getBlockEntitySource(be);
                if (source != null) {
                    source.detachFromBlockEntity(be);
                }
            }
        }
    }
}
