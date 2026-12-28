package net.zic.ascension.api.ascension.core.event;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/**
 * An event for the ECS system whose's component is attached to an entity.
 */
public class EcsEvent extends Event implements IModBusEvent {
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
