package net.zic.ascension.api.ascension.core.ecs_entity;

import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.ascension.event.ecs_entity.EcsEntityEvent;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class EcsEntityEventRouter {
    private static final Set<Class<? extends OriginSourceEvent>> REGISTERED_EVENTS = ConcurrentHashMap.newKeySet();
    private static final Set<Class<? extends OriginSourceEvent>> SUBSCRIBED_KEYS = ConcurrentHashMap.newKeySet();
    private static final Map<Class<?>, List<Class<? extends OriginSourceEvent>>> HIERARCHY_CACHE = new ConcurrentHashMap<>();

    // Strictly identity-keyed per OriginSource so Zombie1 and Zombie2 never collide
    private static final Map<OriginSource, Set<EcsEntityInstance>> PENDING_BATCHES = new IdentityHashMap<>();

    static {
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> flushAllBatches());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> clearPendingBatches());
    }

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
            if ("Pre".equals(targetClass.getSimpleName())) {
                continue;
            }
            if (!REGISTERED_EVENTS.add(targetClass)) {
                continue;
            }
            if (SUBSCRIBED_KEYS.add(targetClass)) {
                HIERARCHY_CACHE.clear();
            }

            Class<E> eventClass = (Class<E>) targetClass;
            boolean isImmediateLifecycleEvent = EcsEntityEvent.Added.class.isAssignableFrom(targetClass)
                    || EcsEntityEvent.Removed.class.isAssignableFrom(targetClass);

            NeoForge.EVENT_BUS.addListener(eventClass, event -> {
                OriginSource source = event.getSource();
                if (source == null || !source.hasDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get())) {
                    return;
                }

                EcsEntityHolder targetHolder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
                if (targetHolder == null) {
                    return;
                }

                if (isImmediateLifecycleEvent) {
                    List<EcsEntityInstance> matchedForSource = new ArrayList<>(2);
                    AscensionOriginSourceHelper.dispatchEventHierarchy(source, event, (instance, e) -> {
                        if (isOwnedByHolder(targetHolder, instance)) {
                            matchedForSource.add(instance);
                        }
                    });

                    for (EcsEntityInstance instance : matchedForSource) {
                        EcsEntityHolder currentHolder = source
                                .getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
                        if (currentHolder != null && isOwnedByHolder(currentHolder, instance)) {
                            instance.recheck(source);
                        }
                    }
                } else {
                    synchronized (PENDING_BATCHES) {
                        final Set<EcsEntityInstance>[] batchHolder = new Set[] { PENDING_BATCHES.get(source) };
                        AscensionOriginSourceHelper.dispatchEventHierarchy(source, event, (instance, e) -> {
                            if (isOwnedByHolder(targetHolder, instance)) {
                                Set<EcsEntityInstance> set = batchHolder[0];
                                if (set == null) {
                                    set = Collections.newSetFromMap(new IdentityHashMap<>());
                                    PENDING_BATCHES.put(source, set);
                                    batchHolder[0] = set;
                                }
                                set.add(instance);
                            }
                        });
                    }
                }
            });
        }
    }

    private static boolean isOwnedByHolder(EcsEntityHolder holder, EcsEntityInstance instance) {
        if (instance == null) {
            return false;
        }
        Identifier id = instance.getEcsEntityId();
        return holder.getEcsEntity(id) == instance || holder.getSuspendedEcsEntity(id) == instance;
    }

    public static void flushBatch(OriginSource source) {
        if (source == null) {
            return;
        }
        List<EcsEntityInstance> toRecheck;
        synchronized (PENDING_BATCHES) {
            Set<EcsEntityInstance> set = PENDING_BATCHES.remove(source);
            if (set == null || set.isEmpty()) {
                return;
            }
            toRecheck = new ArrayList<>(set);
        }

        if (!source.hasDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get())) {
            return;
        }

        for (EcsEntityInstance instance : toRecheck) {
            EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
            if (holder != null && isOwnedByHolder(holder, instance)) {
                instance.recheck(source);
            }
        }
    }

    public static void flushAllBatches() {
        List<OriginSource> sources;
        synchronized (PENDING_BATCHES) {
            if (PENDING_BATCHES.isEmpty()) {
                return;
            }
            sources = new ArrayList<>(PENDING_BATCHES.keySet());
        }
        for (OriginSource source : sources) {
            flushBatch(source);
        }
    }

    public static void clearPendingBatches() {
        synchronized (PENDING_BATCHES) {
            PENDING_BATCHES.clear();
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
