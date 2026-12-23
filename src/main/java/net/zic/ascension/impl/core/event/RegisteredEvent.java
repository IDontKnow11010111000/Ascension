package net.zic.ascension.impl.core.event;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.event.EcsEvent;
import net.zic.ascension.api.ascension.core.event.EventSource;

public class RegisteredEvent extends EcsEvent {
    public RegisteredEvent(Identifier ecsEntityId, EventSource source) {
        super(ecsEntityId, source);
    }
}
