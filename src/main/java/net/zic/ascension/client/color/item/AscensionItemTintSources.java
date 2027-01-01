package net.zic.ascension.client.color.item;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.zic.ascension.AscensionCraft;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID, value = Dist.CLIENT)
public final class AscensionItemTintSources {
    private AscensionItemTintSources() {
    }

    @SubscribeEvent
    public static void registerItemTintSources(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(AscensionCraft.prefix("constant_tint"), EcsConstantTintSource.MAP_CODEC);
        event.register(AscensionCraft.prefix("lerp_tint"), EcsLerpTintSource.MAP_CODEC);
        event.register(AscensionCraft.prefix("gradient_tint"), EcsGradientTintSource.MAP_CODEC);
        event.register(AscensionCraft.prefix("channel_tint"), EcsChannelTintSource.MAP_CODEC);
    }
}
