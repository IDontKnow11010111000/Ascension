package net.zic.ascension.impl.core.system.legacy;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.datapack.path.realm.PathRealmChangeEvent;
import net.zic.ascension.api.ascension.event.ecs_entity.EcsCultivationEvent;
import net.zic.ascension.api.ascension.event.path.PathAddedEvent;
import net.zic.ascension.api.ascension.event.path.PathMajorRealmLostEvent;
import net.zic.ascension.api.ascension.event.path.PathRemovedEvent;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID)
public final class EcsCultivationEventBridge {

    private EcsCultivationEventBridge() {
    }

    @SubscribeEvent
    public static void onPathAdded(PathAddedEvent.Post event) {
        NeoForge.EVENT_BUS.post(new EcsCultivationEvent.Added(
                event.getSource(), event.getPathIdentifier(), event.getPathInstance()));
    }

    @SubscribeEvent
    public static void onPathRemoved(PathRemovedEvent.Post event) {
        NeoForge.EVENT_BUS.post(new EcsCultivationEvent.Removed(
                event.getSource(), event.getPathIdentifier(), event.getPathInstance()));
    }

    @SubscribeEvent
    public static void onPathRealmUp(PathRealmChangeEvent.PathRealmUpEvent event) {
        NeoForge.EVENT_BUS.post(new EcsCultivationEvent.RealmUp(
                event.getSource(), event.getPathId(), event.getPathInstance(),
                event.getOldRealm(), event.getRealm()));
    }

    @SubscribeEvent
    public static void onPathRealmDown(PathRealmChangeEvent.PathRealmDownEvent event) {
        NeoForge.EVENT_BUS.post(new EcsCultivationEvent.RealmDown(
                event.getSource(), event.getPathId(), event.getPathInstance(),
                event.getOldRealm(), event.getRealm()));
    }

    @SubscribeEvent
    public static void onPathMajorRealmLost(PathMajorRealmLostEvent event) {
        NeoForge.EVENT_BUS.post(new EcsCultivationEvent.MajorRealmLost(
                event.getSource(), event.getPathIdentifier(), event.getPathInstance(),
                event.getPreviousMajorRealm()));
    }
}
