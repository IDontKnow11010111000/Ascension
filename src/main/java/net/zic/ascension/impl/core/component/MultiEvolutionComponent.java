package net.zic.ascension.impl.core.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.CompiledBoolPredicate;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.api.ascension.event.ecs_entity.EcsEntityEvent;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;
import net.zic.ascension.impl.core.predicate.BoolOperand;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Allows this EcsEntity (along with any required sibling EcsEntities) to
 * undergo a player-triggered or automatic multi-evolution into a target
 * EcsEntity when the condition passes.
 */
@RegisterEcsComponent
public class MultiEvolutionComponent implements EcsComponent<MultiEvolutionComponent.Data> {

    private static final SerializerHandler<Data> SERIALIZER_HANDLER = new DataSerializerHandler();
    private static final SyncHandler<Data> SYNC_HANDLER = new SyncHandler.UnitSyncHandler<>();

    private final List<Identifier> requiredEntities;
    private final Identifier targetEntity;
    private final Optional<BoolOperand> condition;
    private final boolean manual;
    private volatile CompiledBoolPredicate compiledCondition;

    public static MultiEvolutionComponent ofPredicate(
            List<Identifier> requiredEntities,
            Identifier targetEntity,
            Optional<EcsPredicate> predicate) {
        return new MultiEvolutionComponent(requiredEntities, targetEntity, predicate.map(BoolOperand::ofPredicate),
                false);
    }

    public static MultiEvolutionComponent ofPredicate(
            List<Identifier> requiredEntities,
            Identifier targetEntity,
            Optional<EcsPredicate> predicate,
            boolean manual) {
        return new MultiEvolutionComponent(requiredEntities, targetEntity, predicate.map(BoolOperand::ofPredicate),
                manual);
    }

    public MultiEvolutionComponent(
            List<Identifier> requiredEntities,
            Identifier targetEntity,
            Optional<BoolOperand> condition,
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

        if (condition != null) {
            condition.ifPresent(op -> op.validate("condition"));
        }
        this.condition = condition == null ? Optional.empty() : condition;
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

    public Optional<BoolOperand> getCondition() {
        return condition;
    }

    private CompiledBoolPredicate compiled() {
        CompiledBoolPredicate fn = compiledCondition;
        if (fn == null) {
            fn = condition.map(PredicateCompiler::compileBoolOperand)
                    .orElse(CompiledBoolPredicate.ALWAYS_TRUE);
            compiledCondition = fn;
        }
        return fn;
    }

    public boolean isConditionStillMet(OriginSource source, EcsEntityInstance archivedParent) {
        if (source == null || archivedParent == null) {
            return false;
        }
        if (condition.isEmpty()) {
            return true;
        }

        CompiledBoolPredicate fn = compiled();
        EcsEntityHolder holder = source.getDataSource(
                net.zic.ascension.api.ascension.core.CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null) {
            return fn.test(source, archivedParent);
        }

        return holder.checkWithArchivedConsumed(
                targetEntity,
                getConsumedEntities(archivedParent),
                () -> fn.test(source, archivedParent));
    }

    public boolean hasStructuralRequirements(EcsEntityHolder holder, EcsEntityInstance self) {
        if (holder == null || self == null) {
            return false;
        }

        Identifier selfId = self.getEcsEntityId();
        if (selfId.equals(targetEntity)) {
            return false;
        }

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

        for (Identifier req : requiredEntities) {
            if (!req.equals(selfId) && !holder.hasEcsEntity(req)) {
                return false;
            }
        }

        return true;
    }

    public boolean canEvolve(OriginSource source, EcsEntityHolder holder, EcsEntityInstance self) {
        if (source == null || !hasStructuralRequirements(holder, self)) {
            return false;
        }
        if (condition.isEmpty()) {
            return true;
        }
        return compiled().test(source, self);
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
                condition.map(BoolOperand::recheckOn).orElse(Set.of()));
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
                BoolOperand.CODEC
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
