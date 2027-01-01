package net.zic.ascension.client.color.block;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.zic.ascension.AscensionCraft;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID, value = Dist.CLIENT)
public final class AscensionBlockColors {
    private AscensionBlockColors() {
    }

    @SubscribeEvent
    public static void registerBlockColors(RegisterColorHandlersEvent.BlockTintSources event) {
        BlockTintSources.bootstrap();
        // Will iterate EcsRegistries.FINALIZED_ENTITIES once ModelComponent is updated
    }
}
