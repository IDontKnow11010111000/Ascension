package net.zic.ascension.api.ascension.core.ecs_entity;

import com.mojang.serialization.Codec;
import net.minecraft.util.ExtraCodecs;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.DataResult;
import net.minecraft.network.codec.ByteBufCodecs;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.api.ascension.core.RegisterEcsEntity;

import java.util.Set;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.HashMap;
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
    private List<JsonElement> components;

    public RawEcsEntity(Optional<List<Identifier>> extendsEntities, List<JsonElement> components) {
        this.extendsEntities = extendsEntities;
        this.components = components;
    }

    public static void bootstrap() {
        EcsEntityType.registerType(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "ecs_entity"),
                getCodec());
    }

    @Override
    public MapCodec<RawEcsEntity> codec() {
        return getCodec();
    }

    public static MapCodec<RawEcsEntity> getCodec() {
        return RecordCodecBuilder.<RawEcsEntity>mapCodec(instance -> instance.group(
                Codec.list(Identifier.CODEC).optionalFieldOf("extends").forGetter(RawEcsEntity::getExtends),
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
     * Resolves imports recursivly first, then appends it's own components()
     */
    private List<JsonElement> resolve(Map<Identifier, RawEcsEntity> lookup, Set<Identifier> activeChain) {
        if (extendsEntities.isEmpty()) {
            return List.copyOf(components);
        }

        List<JsonElement> list = new ArrayList<>();
        for (Identifier parentId : extendsEntities.get()) {
            if (!activeChain.add(parentId)) {
                AscensionCraft.LOGGER.error("Circular EcsEntity inheritance detected involving: {}", parentId);
                continue;
            }

            RawEcsEntity parent = lookup.get(parentId);
            if (parent == null) {
                AscensionCraft.LOGGER.error("Nonexistent base entity: {}", parentId);
            } else {
                list.addAll(parent.resolve(lookup, activeChain));
            }

            activeChain.remove(parentId);
        }

        list.addAll(this.components);
        return list;
    }

    public Optional<EcsEntity> finalize(Identifier selfId, Map<Identifier, RawEcsEntity> lookup) {
        Set<Identifier> activeChain = new HashSet<>();
        activeChain.add(selfId);

        Map<Identifier, EcsComponent<?>> componentMap = new LinkedHashMap<>();

        for (JsonElement rawComp : resolve(lookup, activeChain)) {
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

        return Optional.of(new EcsEntity(extendsEntities, List.copyOf(componentMap.values())));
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
