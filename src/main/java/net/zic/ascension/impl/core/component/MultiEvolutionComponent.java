package net.zic.ascension.impl.core.component;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import net.zic.ascension.api.ascension.event.ecs_entity.EcsEntityEvent;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Allows this EcsEntity (along with any required sibling EcsEntities) to
 * undergo
 * a player-triggered multi-evolution into a target EcsEntity when the predicate
 * passes.
 */
@RegisterEcsComponent
public class MultiEvolutionComponent implements EcsComponent<MultiEvolutionComponent.Data> {

    private static final SerializerHandler<Data> SERIALIZER_HANDLER = new DataSerializerHandler();
    private static final SyncHandler<Data> SYNC_HANDLER = new SyncHandler.UnitSyncHandler<>();

    private final List<Identifier> requiredEntities;
    private final Identifier targetEntity;
    private final Optional<EcsPredicate> condition;
    private final boolean manual;

    public MultiEvolutionComponent(
            List<Identifier> requiredEntities,
            Identifier targetEntity,
            Optional<EcsPredicate> predicate) {
        this(requiredEntities, targetEntity, predicate, false);
    }

    public MultiEvolutionComponent(
            List<Identifier> requiredEntities,
            Identifier targetEntity,
            Optional<EcsPredicate> predicate,
            boolean manual) {
        this.targetEntity = targetEntity;
        this.manual = manual;

        if (requiredEntities.contains(targetEntity)) {
            AscensionCraft.LOGGER.warn(
                    "MultiEvolutionComponent targeting '{}' listed its own target_entity in required_entities; stripping it automatically.",
                    targetEntity);
        }

        this.requiredEntities = requiredEntities.stream()
                .filter(req -> !req.equals(targetEntity))
                .distinct()
                .toList();

        if (predicate != null && predicate.isPresent() && !(predicate.get() instanceof BoolPredicate)) {
            AscensionCraft.LOGGER.error(
                    "MultiEvolutionComponent 'predicate' should be a BoolPredicate, but received: {} (will always evaluate to false)",
                    predicate.get().identifier());
        }
        this.condition = predicate;
    }

    public boolean isManual() {
        return manual;
    }

    public List<Identifier> getRequiredEntities() {
        return requiredEntities;
    }

    public Identifier getTargetEntity() {
        return targetEntity;
    }

    public Optional<EcsPredicate> getCondition() {
        return condition;
    }

    /**
     * Checks whether this evolution's predicate condition still passes for an
     * archived parent entity (ignoring entity ownership checks since the parent
     * and required siblings were consumed by the evolution itself).
     */
    public boolean isConditionStillMet(OriginSource source, EcsEntityInstance archivedParent) {
        if (source == null || archivedParent == null) {
            return false;
        }
        if (condition.isEmpty()) {
            return true;
        }

        EcsEntityHolder holder = source.getDataSource(
                net.zic.ascension.api.ascension.core.CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null) {
            return Boolean.TRUE.equals(condition.get().check(source, archivedParent));
        }

        return holder.checkWithArchivedConsumed(
                targetEntity,
                getConsumedEntities(archivedParent),
                () -> Boolean.TRUE.equals(condition.get().check(source, archivedParent)));
    }

    /**
     * Checks whether the player owns the evolving entity and all required
     * sibling entities, and does not already own the target entity—without
     * evaluating {@link #condition}.
     */
    public boolean hasStructuralRequirements(EcsEntityHolder holder, EcsEntityInstance self) {
        if (holder == null || self == null) {
            return false;
        }

        Identifier selfId = self.getEcsEntityId();
        if (selfId.equals(targetEntity)) {
            return false;
        }

        // Must own the evolving entity itself, and not already own the target entity
        if (!holder.hasEcsEntity(selfId) || holder.hasEcsEntity(targetEntity)) {
            return false;
        }

        if (holder.isRevoking(selfId) || holder.isRevoking(targetEntity)) {
            return false;
        }
        for (Identifier req : requiredEntities) {
            if (holder.isRevoking(req)) {
                return false;
            }
        }

        // Must own all additional required entities (excluding selfId if listed)
        for (Identifier req : requiredEntities) {
            if (!req.equals(selfId) && !holder.hasEcsEntity(req)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Checks whether the player currently meets all entity and predicate
     * requirements
     * to choose this multi-evolution.
     */
    public boolean canEvolve(OriginSource source, EcsEntityHolder holder, EcsEntityInstance self) {
        if (source == null || !hasStructuralRequirements(holder, self)) {
            return false;
        }

        if (condition.isEmpty()) {
            return true;
        }

        if (condition.isEmpty()) {
            return true;
        }
        EcsPredicate cond = condition.get();
        if (!(cond instanceof BoolPredicate)) {
            AscensionCraft.LOGGER.error(
                    "MultiEvolutionComponent 'condition' is not a BoolPredicate ({}); evaluating to false",
                    cond.identifier());
            return false;
        }
        Object result = cond.check(source, self);
        if (!(result instanceof Boolean boolResult)) {
            AscensionCraft.LOGGER.error(
                    "MultiEvolutionComponent 'condition' ({}) returned non-Boolean result: {} (evaluating to false)",
                    cond.identifier(),
                    result == null ? "null" : result.getClass().getName());
            return false;
        }
        return boolResult;
    }

    public Set<Identifier> getConsumedEntities(EcsEntityInstance self) {
        Identifier selfId = self.getEcsEntityId();
        Set<Identifier> consumed = new LinkedHashSet<>();
        consumed.add(selfId);
        for (Identifier req : requiredEntities) {
            if (!req.equals(selfId)) {
                consumed.add(req);
            }
        }
        return Collections.unmodifiableSet(consumed);
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> set = new HashSet<>(
                condition.map(EcsPredicate::recheckOn).orElse(Set.of()));
        set.add(EcsEntityEvent.Added.class);
        set.add(EcsEntityEvent.Removed.class);
        return set;
    }

    @Override
    public Data newData(RegistryAccess access) {
        return new Data();
    }

    @Override
    public SerializerHandler<Data> serializerHandler() {
        return SERIALIZER_HANDLER;
    }

    @Override
    public SyncHandler<Data> syncHandler() {
        return SYNC_HANDLER;
    }

    // ──Data────────────────────────────────────────────────────────────────────

    public static final class Data implements EcsComponentData {
    }

    private static final class DataSerializerHandler implements SerializerHandler<Data> {
        @Override
        public Data read(ValueInput input, RegistryAccess access) {
            return new Data();
        }

        @Override
        public void write(Data writable, ValueOutput output, RegistryAccess access) {
        }
    }

    // ──Codec & Identifier──────────────────────────────────────────────────────

    @Override
    public MapCodec<? extends EcsComponent<Data>> codec() {
        return getCodec();
    }

    public static MapCodec<MultiEvolutionComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.listOf()
                        .optionalFieldOf("required_entities", List.of())
                        .forGetter(MultiEvolutionComponent::getRequiredEntities),
                Identifier.CODEC
                        .fieldOf("target_entity")
                        .forGetter(MultiEvolutionComponent::getTargetEntity),
                EcsPredicate.CODEC
                        .optionalFieldOf("condition")
                        .forGetter(MultiEvolutionComponent::getCondition),
                Codec.BOOL
                        .optionalFieldOf("manual", false)
                        .forGetter(MultiEvolutionComponent::isManual))
                .apply(instance, MultiEvolutionComponent::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "multi_evolution");
    }
}
