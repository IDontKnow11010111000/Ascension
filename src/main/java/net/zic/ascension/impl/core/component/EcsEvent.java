package net.zic.ascension.api.ascension.core.system;

import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;

public class EcsEvent extends Event {
    private final Entity entity;

    public EcsEvent(Entity entity) {
        this.entity = entity;
    }

    public Entity getEntity() {
        return entity;
    }
}
