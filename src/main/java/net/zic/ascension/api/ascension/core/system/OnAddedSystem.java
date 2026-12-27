package net.zic.ascension.api.ascension.core.system;

import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;

/**
 * Systems which do things when an EcsEntity is added to an origin source
 */
public interface OnAddedSystem extends EcsSystem {
    abstract void onAdded(OriginSource source, EcsEntityInstance instance);

    abstract void onRemoved(OriginSource source, EcsEntityInstance instance);
}
