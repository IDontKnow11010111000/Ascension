package net.zic.ascension.api.ascension.core.ecs_entity;

import net.neoforged.neoforge.common.NeoForge;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class EcsEntityEventRouter {
    private static final Set<Class<? extends OriginSourceEvent>> REGISTERED_EVENTS = ConcurrentHashMap.newKeySet();
    private static final Set<Class<? extends OriginSourceEvent>> SUBSCRIBED_KEYS = ConcurrentHashMap.newKeySet();
    private static final Map<Class<?>, List<Class<? extends OriginSourceEvent>>> HIERARCHY_CACHE = new ConcurrentHashMap<>();

    private EcsEntityEventRouter() {
    }

    @SuppressWarnings("unchecked")
    public static <E extends OriginSourceEvent> void ensureEventRegistered(
            Class<? extends OriginSourceEvent> rawClass) {
        if (SUBSCRIBED_KEYS.add(rawClass)) {
            HIERARCHY_CACHE.clear();
        }

        List<Class<? extends OriginSourceEvent>> concreteTargets = resolveConcreteEventClasses(rawClass);
        for (Class<? extends OriginSourceEvent> targetClass : concreteTargets) {
            if (!REGISTERED_EVENTS.add(targetClass)) {
                continue;
            }
            if (SUBSCRIBED_KEYS.add(targetClass)) {
                HIERARCHY_CACHE.clear();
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
    }

    @SuppressWarnings("unchecked")
    private static List<Class<? extends OriginSourceEvent>> resolveConcreteEventClasses(
            Class<? extends OriginSourceEvent> rawClass) {
        if (!Modifier.isAbstract(rawClass.getModifiers())) {
            return List.of(rawClass);
        }

        List<Class<? extends OriginSourceEvent>> results = new ArrayList<>();
        for (Class<?> nested : rawClass.getDeclaredClasses()) {
            if ("Post".equals(nested.getSimpleName())
                    && !Modifier.isAbstract(nested.getModifiers())
                    && OriginSourceEvent.class.isAssignableFrom(nested)) {
                return List.of((Class<? extends OriginSourceEvent>) nested);
            }
            if (!Modifier.isAbstract(nested.getModifiers())
                    && OriginSourceEvent.class.isAssignableFrom(nested)) {
                results.add((Class<? extends OriginSourceEvent>) nested);
            }
        }

        if (results.isEmpty()) {
            AscensionCraft.LOGGER.warn(
                    "Cannot register abstract OriginSourceEvent {} without concrete nested subclasses",
                    rawClass.getName());
        }
        return results;
    }

    public static List<Class<? extends OriginSourceEvent>> getMatchingRegisteredKeys(Class<?> concreteEventClass) {
        return HIERARCHY_CACHE.computeIfAbsent(concreteEventClass, cls -> {
            List<Class<? extends OriginSourceEvent>> matches = new ArrayList<>();
            for (Class<? extends OriginSourceEvent> registered : SUBSCRIBED_KEYS) {
                if (registered.isAssignableFrom(cls)) {
                    matches.add(registered);
                }
            }
            return matches.isEmpty() ? Collections.emptyList() : List.copyOf(matches);
        });
    }
}
