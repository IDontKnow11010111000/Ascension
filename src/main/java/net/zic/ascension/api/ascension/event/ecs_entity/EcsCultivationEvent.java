package net.zic.ascension.api.ascension.event.ecs_entity;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.path.PathInstance;
import net.zic.ascension.api.ascension.core.path.realm.Realm;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

/**
 * Unified ECS-facing path event hierarchy. Predicates subscribing to
 * {@link EcsCultivationEvent}
 * automatically re-evaluate on path addition, removal, realm
 * advancement/regression, and major realm loss.
 */
public abstract class EcsCultivationEvent extends OriginSourceEvent {

    private final Identifier pathId;
    private final PathInstance<?> pathInstance;

    protected EcsCultivationEvent(OriginSource source, Identifier pathId, PathInstance<?> pathInstance) {
        super(source);
        this.pathId = pathId;
        this.pathInstance = pathInstance;
    }

    public Identifier getPathId() {
        return pathId;
    }

    public PathInstance<?> getPathInstance() {
        return pathInstance;
    }

    public static final class Added extends EcsCultivationEvent {
        public Added(OriginSource source, Identifier pathId, PathInstance<?> pathInstance) {
            super(source, pathId, pathInstance);
        }
    }

    public static final class Removed extends EcsCultivationEvent {
        public Removed(OriginSource source, Identifier pathId, PathInstance<?> pathInstance) {
            super(source, pathId, pathInstance);
        }
    }

    public static final class RealmUp extends EcsCultivationEvent {
        private final Realm oldRealm;
        private final Realm newRealm;

        public RealmUp(OriginSource source, Identifier pathId, PathInstance<?> pathInstance, Realm oldRealm,
                Realm newRealm) {
            super(source, pathId, pathInstance);
            this.oldRealm = oldRealm;
            this.newRealm = newRealm;
        }

        public Realm getOldRealm() {
            return oldRealm;
        }

        public Realm getNewRealm() {
            return newRealm;
        }
    }

    public static final class RealmDown extends EcsCultivationEvent {
        private final Realm oldRealm;
        private final Realm newRealm;

        public RealmDown(OriginSource source, Identifier pathId, PathInstance<?> pathInstance, Realm oldRealm,
                Realm newRealm) {
            super(source, pathId, pathInstance);
            this.oldRealm = oldRealm;
            this.newRealm = newRealm;
        }

        public Realm getOldRealm() {
            return oldRealm;
        }

        public Realm getNewRealm() {
            return newRealm;
        }
    }

    public static final class MajorRealmLost extends EcsCultivationEvent {
        private final int previousMajorRealm;

        public MajorRealmLost(OriginSource source, Identifier pathId, PathInstance<?> pathInstance,
                int previousMajorRealm) {
            super(source, pathId, pathInstance);
            this.previousMajorRealm = previousMajorRealm;
        }

        public int getPreviousMajorRealm() {
            return previousMajorRealm;
        }
    }
}
