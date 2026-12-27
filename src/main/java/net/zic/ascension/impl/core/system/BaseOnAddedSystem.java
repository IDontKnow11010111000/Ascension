package net.zic.ascension.impl.core.system;

import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.AscensionCraft;

/**
 * The system which handles all of what happens when EcsEntities are
 * added/removed from an origin
 */
public class BaseOnAddedSystem {
    public void onAdded(OriginSource source, EcsEntityInstance instance) {
        if (source == null || instance == null) {
            return;
        }

        SystemRegistry.ON_ADDED_SYSTEMS.values().forEach(system -> system.onAdded(source, instance));
    }

    public void onRemoved(OriginSource source, EcsEntityInstance instance) {
        if (source == null || instance == null) {
            return;
        }

        SystemRegistry.ON_ADDED_SYSTEMS.values().forEach(system -> system.onRemoved(source, instance));
    }
}
