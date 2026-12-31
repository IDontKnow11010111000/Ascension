package net.zic.ascension.impl.core.system.on_added;

import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.system.OnAddedSystem;
import net.zic.ascension.api.rpg_engine.source.OriginSource;

public final class DebugLogOnAddedSystem implements OnAddedSystem {
    public static final DebugLogOnAddedSystem INSTANCE = new DebugLogOnAddedSystem();

    @Override
    public void onAdded(OriginSource source, EcsEntityInstance instance) {
        AscensionCraft.LOGGER.debug("[ECS DEBUG] onAdded: {}", instance.getEcsEntityId());
    }

    @Override
    public void onRemoved(OriginSource source, EcsEntityInstance instance) {
        AscensionCraft.LOGGER.debug("[ECS DEBUG] onRemoved: {}", instance.getEcsEntityId());
    }
}
