package net.zic.ascension.api.ascension.core.ecs_entity;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.minecraft.util.ExtraCodecs;
import com.mojang.serialization.MapCodec;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.AscensionCraft;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.api.ascension.core.RegisterEcsEntity;

import java.util.Set;
import java.util.HashSet;
import java.util.function.Function;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.ArrayList;

/**
 * A ecsEntity as defined in the ecsEntity registry.
 * Holds the configuration and the logic, per-origin state belongs in
 * {@link EcsEntityData}.
 * EcsEntities held by an origin are always accessed through a
 * {@link EcsEntityInstance}, which pairs the ecsEntity with its typed data.
 * 
 * @param the data this ecsEntity creates and runs on
 */
@RegisterEcsEntity
public class RawEcsEntity
        implements EcsEntityType {
    private final Optional<List<Identifier>> extendsEntities;
    private final Boolean isAbstract;
    private List<JsonElement> components;

    public RawEcsEntity(Optional<List<Identifier>> extendsEntities, Boolean isAbstract, List<JsonElement> components) {
        this.extendsEntities = extendsEntities;
        this.isAbstract = isAbstract;
        this.components = components;
    }

    public Boolean isAbstract() {
        return isAbstract;
    }

    public static void bootstrap() {
        EcsEntityType.registerType(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "ecs_entity"),
                getCodec());
    }

    @Override
    public MapCodec<RawEcsEntity> codec() {
        return getCodec();
    }

    private static final Codec<List<Identifier>> EXTENDS_CODEC = Codec.either(
            Identifier.CODEC,
            Codec.list(Identifier.CODEC))
            .xmap(
                    either -> either.map(List::of, Function.identity()),
                    list -> list.size() == 1 ? Either.left(list.getFirst()) : Either.right(list));

    public static MapCodec<RawEcsEntity> getCodec() {
        return RecordCodecBuilder.<RawEcsEntity>mapCodec(instance -> instance.group(
                EXTENDS_CODEC.optionalFieldOf("extends").forGetter(RawEcsEntity::getExtends),
                Codec.BOOL.optionalFieldOf("abstract", false).forGetter(RawEcsEntity::isAbstract),
                Codec.list(ExtraCodecs.JSON).fieldOf("components")
                        .forGetter(RawEcsEntity::getComponents))
                .apply(instance, RawEcsEntity::new));
    }

    public Optional<List<Identifier>> getExtends() {
        return extendsEntities;
    }

    public List<JsonElement> getComponents() {
        return components;
    }

    /**
     * Resolves imports recursively first (deduplicating shared diamond ancestors),
     * then appends its own components().
     */
    private List<JsonElement> resolve(
            Map<Identifier, RawEcsEntity> lookup,
            Set<Identifier> activeChain,
            Set<Identifier> visitedParents) {
        if (extendsEntities.isEmpty()) {
            return List.copyOf(components);
        }

        List<JsonElement> list = new ArrayList<>();
        for (Identifier parentId : extendsEntities.get()) {
            if (!activeChain.add(parentId)) {
                AscensionCraft.LOGGER.error("Circular EcsEntity inheritance detected involving: {}", parentId);
                continue;
            }

            if (visitedParents.add(parentId)) {
                RawEcsEntity parent = lookup.get(parentId);
                if (parent == null) {
                    AscensionCraft.LOGGER.error("Nonexistent base entity: {}", parentId);
                } else {
                    list.addAll(parent.resolve(lookup, activeChain, visitedParents));
                }
            }

            activeChain.remove(parentId);
        }

        list.addAll(this.components);
        return list;
    }

    public Optional<EcsEntity> finalize(Identifier selfId, Map<Identifier, RawEcsEntity> lookup) {
        Set<Identifier> activeChain = new HashSet<>();
        activeChain.add(selfId);

        Set<Identifier> visitedParents = new HashSet<>();
        visitedParents.add(selfId);

        Map<Identifier, EcsComponent<?>> componentMap = new LinkedHashMap<>();

        for (JsonElement rawComp : resolve(lookup, activeChain, visitedParents)) {
            var typeResult = Identifier.CODEC.fieldOf("type").codec().parse(JsonOps.INSTANCE, rawComp);
            if (typeResult.isError()) {
                AscensionCraft.LOGGER.error(
                        "Failed to parse type of a component of EcsEntity, all components (even partial overrides) must have a type field.");
                continue;
            }

            Identifier type = typeResult.getOrThrow();
            if (componentMap.containsKey(type)) {
                EcsComponent<?> patched = overrideComponent(rawComp, componentMap.get(type));
                componentMap.put(type, patched);
            } else {
                parseComponent(rawComp).ifPresent(comp -> componentMap.put(type, comp));
            }
        }

        if (!isAbstract()) {
            return Optional.of(new EcsEntity(extendsEntities, List.copyOf(componentMap.values())));
        } else {
            return Optional.empty();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends EcsComponent<?>> T applyComponentPatch(
            MapCodec<? extends EcsComponent<?>> rawCodec,
            EcsComponent<?> previous,
            JsonElement patchJson) {
        MapCodec<T> codec = (MapCodec<T>) rawCodec;
        T base = (T) previous;
        return EcsComponent.applyPatch(codec, JsonOps.INSTANCE, base, patchJson)
                .resultOrPartial(err -> AscensionCraft.LOGGER.error("Component patch failed: {}", err))
                .orElse(base);
    }

    private EcsComponent<?> overrideComponent(JsonElement newComponent, EcsComponent<?> previous) {
        return applyComponentPatch(previous.codec(), previous, newComponent);
    }

    private Optional<EcsComponent<?>> parseComponent(JsonElement newComponent) {
        var componentResult = EcsComponent.CODEC.parse(JsonOps.INSTANCE, newComponent);

        if (componentResult.isError()) {
            AscensionCraft.LOGGER.error("Failed to parse component {}: {}", newComponent,
                    componentResult.error().get().message());
            return Optional.empty();
        }

        return Optional.of(componentResult.getOrThrow());
    }
}
