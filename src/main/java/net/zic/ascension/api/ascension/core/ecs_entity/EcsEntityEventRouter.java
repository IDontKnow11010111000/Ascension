package net.zic.ascension.api.ascension.core.ecs_entity;

import net.neoforged.neoforge.common.NeoForge;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class EcsEntityEventRouter {
    private static final Set<Class<?>> REGISTERED_EVENTS = ConcurrentHashMap.newKeySet();

    private EcsEntityEventRouter() {
    }

    /**
     * Registers a NeoForge event listener for a concrete OriginSourceEvent subclass
     * once. If an abstract event class is provided, automatically resolves and
     * listens to its concrete {@code Post} nested subclass.
     */
    @SuppressWarnings("unchecked")
    public static <E extends OriginSourceEvent> void ensureEventRegistered(
            Class<? extends OriginSourceEvent> rawClass) {
        Class<? extends OriginSourceEvent> targetClass = resolveConcreteEventClass(rawClass);
        if (targetClass == null || !REGISTERED_EVENTS.add(targetClass)) {
            return;
        }

        Class<E> eventClass = (Class<E>) targetClass;
        NeoForge.EVENT_BUS.addListener(eventClass, event -> {
            OriginSource source = event.getSource();
            if (source == null) {
                return;
            }

            AscensionOriginSourceHelper.dispatchEventHierarchy(source, event, (instance, e) -> {
                instance.recheck(source);
            });
        });
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends OriginSourceEvent> resolveConcreteEventClass(
            Class<? extends OriginSourceEvent> rawClass) {
        if (!Modifier.isAbstract(rawClass.getModifiers())) {
            return rawClass;
        }

        for (Class<?> nested : rawClass.getDeclaredClasses()) {
            if ("Post".equals(nested.getSimpleName())
                    && !Modifier.isAbstract(nested.getModifiers())
                    && OriginSourceEvent.class.isAssignableFrom(nested)) {
                return (Class<? extends OriginSourceEvent>) nested;
            }
        }

        AscensionCraft.LOGGER.warn(
                "Cannot register abstract OriginSourceEvent {} without a concrete nested Post subclass",
                rawClass.getName());
        return null;
    }
}
