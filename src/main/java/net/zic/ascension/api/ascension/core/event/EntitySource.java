package net.zic.ascension.api.ascension.core.event;

import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.minecraft.resources.Identifier;

/**
 * An EventSource that comes from an Entity (living or otherwise)
 */
public class EntitySource implements EventSource {
    private final OriginSource source;

    public EntitySource(OriginSource source) {
        this.source = source;
    }

    public EcsEntityInstance getEcsEntityInstance(Identifier id) {
        return AscensionOriginSourceHelper.getEcsEntity(source, id);
    }
}
