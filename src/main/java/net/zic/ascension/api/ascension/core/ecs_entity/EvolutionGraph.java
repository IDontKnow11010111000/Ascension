package net.zic.ascension.api.ascension.core.ecs_entity;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.impl.core.component.MultiEvolutionComponent;
import net.zic.ascension.impl.core.component.RequirementComponent;
import net.zic.ascension.AscensionCraft;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Immutable load-time lookup graph for MultiEvolutionComponent edges.
 * Built once after EcsEntity finalization to eliminate runtime graph walks.
 */
public final class EvolutionGraph {

    public record Edge(
            Identifier sourceId,
            Identifier targetId,
            Set<Identifier> consumedIds,
            boolean manual,
            Set<Class<? extends OriginSourceEvent>> recheckEvents) {
    }

    private static volatile EvolutionGraph INSTANCE = new EvolutionGraph(
            Map.of(), Map.of(), Map.of(), Map.of());

    private final Map<Identifier, List<Edge>> incomingEdges;
    private final Map<Identifier, List<Edge>> outgoingEdges;
    private final Map<Identifier, Set<Identifier>> transitiveAncestors;
    private final Map<Identifier, Set<Identifier>> transitiveDescendants;

    private EvolutionGraph(
            Map<Identifier, List<Edge>> incomingEdges,
            Map<Identifier, List<Edge>> outgoingEdges,
            Map<Identifier, Set<Identifier>> transitiveAncestors,
            Map<Identifier, Set<Identifier>> transitiveDescendants) {
        this.incomingEdges = incomingEdges;
        this.outgoingEdges = outgoingEdges;
        this.transitiveAncestors = transitiveAncestors;
        this.transitiveDescendants = transitiveDescendants;
    }

    public static EvolutionGraph get() {
        return INSTANCE;
    }

    public static void rebuild(Map<Identifier, EcsEntity> finalizedEntities) {
        Map<Identifier, List<Edge>> incoming = new HashMap<>();
        Map<Identifier, List<Edge>> outgoing = new HashMap<>();

        for (Map.Entry<Identifier, EcsEntity> entry : finalizedEntities.entrySet()) {
            Identifier sourceId = entry.getKey();
            EcsEntity entity = entry.getValue();

            entity.getComponent(MultiEvolutionComponent.class, AscensionCraft.prefix("multi_evolution"))
                    .ifPresent(evo -> {
                        Identifier targetId = evo.getTargetEntity();
                        Set<Identifier> consumed = new HashSet<>(evo.getRequiredEntities());
                        consumed.add(sourceId);
                        Set<Identifier> immutableConsumed = Set.copyOf(consumed);

                        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>(evo.recheckOn());
                        entity.getComponent(RequirementComponent.class, AscensionCraft.prefix("requirement"))
                                .ifPresent(req -> events.addAll(req.recheckOn()));

                        Edge edge = new Edge(sourceId, targetId, immutableConsumed, evo.isManual(), Set.copyOf(events));
                        incoming.computeIfAbsent(targetId, k -> new ArrayList<>()).add(edge);
                        outgoing.computeIfAbsent(sourceId, k -> new ArrayList<>()).add(edge);
                    });
        }

        Map<Identifier, List<Edge>> frozenIncoming = new HashMap<>();
        incoming.forEach((k, v) -> frozenIncoming.put(k, List.copyOf(v)));

        Map<Identifier, List<Edge>> frozenOutgoing = new HashMap<>();
        outgoing.forEach((k, v) -> frozenOutgoing.put(k, List.copyOf(v)));

        // Pre-compute transitive consumed ancestors per target
        Map<Identifier, Set<Identifier>> ancestorsMap = new HashMap<>();
        for (Identifier targetId : frozenIncoming.keySet()) {
            Set<Identifier> ancestors = new HashSet<>();
            Set<Identifier> visited = new HashSet<>();
            Deque<Identifier> queue = new ArrayDeque<>();
            queue.add(targetId);

            while (!queue.isEmpty()) {
                Identifier current = queue.poll();
                if (!visited.add(current)) {
                    continue;
                }
                for (Edge edge : frozenIncoming.getOrDefault(current, List.of())) {
                    ancestors.addAll(edge.consumedIds());
                    for (Identifier parent : edge.consumedIds()) {
                        if (!visited.contains(parent)) {
                            queue.add(parent);
                        }
                    }
                }
            }

            ancestorsMap.put(targetId, Set.copyOf(ancestors));
        }

        // Pre-compute transitive descendants for every source or required entity
        Map<Identifier, Set<Identifier>> descendantsMap = new HashMap<>();
        Set<Identifier> allSources = new HashSet<>(frozenOutgoing.keySet());
        for (List<Edge> edges : frozenIncoming.values()) {
            for (Edge edge : edges) {
                allSources.addAll(edge.consumedIds());
            }
        }

        for (Identifier startId : allSources) {
            Set<Identifier> descendants = new HashSet<>();
            Deque<Identifier> queue = new ArrayDeque<>();
            queue.add(startId);

            while (!queue.isEmpty()) {
                Identifier current = queue.poll();
                for (Edge edge : frozenOutgoing.getOrDefault(current, List.of())) {
                    if (descendants.add(edge.targetId())) {
                        queue.add(edge.targetId());
                    }
                }
                for (List<Edge> edges : frozenIncoming.values()) {
                    for (Edge edge : edges) {
                        if (edge.consumedIds().contains(current) && descendants.add(edge.targetId())) {
                            queue.add(edge.targetId());
                        }
                    }
                }
            }

            if (!descendants.isEmpty()) {
                descendantsMap.put(startId, Set.copyOf(descendants));
            }
        }

        INSTANCE = new EvolutionGraph(
                Collections.unmodifiableMap(frozenIncoming),
                Collections.unmodifiableMap(frozenOutgoing),
                Collections.unmodifiableMap(ancestorsMap),
                Collections.unmodifiableMap(descendantsMap));
    }

    public List<Edge> getIncomingEdges(Identifier targetId) {
        return incomingEdges.getOrDefault(targetId, List.of());
    }

    public Set<Identifier> getTransitiveAncestors(Identifier targetId) {
        return transitiveAncestors.getOrDefault(targetId, Set.of());
    }

    public Set<Identifier> getTransitiveDescendants(Identifier entityId) {
        return transitiveDescendants.getOrDefault(entityId, Set.of());
    }
}
