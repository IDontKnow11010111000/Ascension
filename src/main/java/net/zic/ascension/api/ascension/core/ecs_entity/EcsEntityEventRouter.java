package net.zic.ascension.api.ascension.core.ecs_entity;

import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

@EventBusSubscriber(modid = "ascension")
public final class EcsEntityEventRouter {

    private EcsEntityEventRouter() {
    }

    @SubscribeEvent
    public static void onOriginSourceEvent(OriginSourceEvent event) {
        OriginSource source = event.getSource();

        AscensionOriginSourceHelper.dispatchEcsEvent(source, event, (instance, e) -> {

        });
    }
}
