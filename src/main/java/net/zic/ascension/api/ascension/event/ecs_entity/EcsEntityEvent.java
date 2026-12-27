package net.zic.ascension.api.ascension.event.ecs_entity;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;

public abstract class EcsEntityEvent extends Event {
    private final OriginSource source;
    private final EcsEntityInstance instance;

    protected EcsEntityEvent(OriginSource source, EcsEntityInstance instance) {
        this.source = source;
        this.instance = instance;
    }

    public OriginSource getSource() {
        return source;
    }

    public EcsEntityInstance getEcsEntityInstance() {
        return instance;
    }

    public Identifier getEcsEntityIdentifier() {
        return instance.getEcsEntityId();
    }

    public EcsEntity getEcsEntity() {
        return instance.getEcsEntity();
    }

    public abstract static class Added extends EcsEntityEvent {
        protected Added(OriginSource source, EcsEntityInstance instance) {
            super(source, instance);
        }

        public static final class Pre extends Added implements ICancellableEvent {
            public Pre(OriginSource source, EcsEntityInstance instance) {
                super(source, instance);
            }
        }

        public static final class Post extends Added {
            public Post(OriginSource source, EcsEntityInstance instance) {
                super(source, instance);
            }
        }
    }

    public abstract static class Removed extends EcsEntityEvent {
        protected Removed(OriginSource source, EcsEntityInstance instance) {
            super(source, instance);
        }

        public static final class Pre extends Removed implements ICancellableEvent {
            public Pre(OriginSource source, EcsEntityInstance instance) {
                super(source, instance);
            }
        }

        public static final class Post extends Removed {
            public Post(OriginSource source, EcsEntityInstance instance) {
                super(source, instance);
            }
        }
    }
}
