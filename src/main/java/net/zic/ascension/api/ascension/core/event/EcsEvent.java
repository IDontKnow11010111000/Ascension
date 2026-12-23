package net.zic.ascension.api.ascension.core.event;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.Event;

/**
 * An event for the ECS system whose's component is attached to an entity.
 */
public class EcsEvent extends Event {
    private final Identifier ecsEntityId;
    private final EventSource source;

    public EcsEvent(Identifier ecsEntityId, EventSource source) {
        this.ecsEntityId = ecsEntityId;
        this.source = source;
    }

    public Identifier getEcsEntityId() {
        return ecsEntityId;
    }

    public EventSource getSource() {
        return source;
    }
}
