package net.zic.ascension.api.ascension.core.event;

import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.minecraft.resources.Identifier;

public interface EventSource {
    // TODO: getEcsEntities(a reference to the minecraft world, that is to say, I
    // have no clue)
    // It should take in enough to implement both EntitySource and BlockSource from
    // just storing the block position and the entity uuid
    EcsEntityInstance getEcsEntityInstance(Identifier id);
}
