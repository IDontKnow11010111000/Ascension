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
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.CompiledBoolPredicate;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;
import net.zic.ascension.impl.core.predicate.BoolOperand;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Adds child EcsEntities when this entity is added or when each entry's
 * BoolOperand passes.
 * Tracks added IDs in Data so they can be unwound on save and replayed on load.
 */
@RegisterEcsComponent
public class AddEcsEntitiesComponent implements EcsComponent<AddEcsEntitiesComponent.Data> {

    private static final SerializerHandler<Data> SERIALIZER_HANDLER = new DataSerializerHandler();
    private static final SyncHandler<Data> SYNC_HANDLER = new DataSyncHandler();

    public static final class AddEntry {
        private final Identifier entity;
        private final Optional<BoolOperand> condition;
        private volatile CompiledBoolPredicate compiledCondition;

        public AddEntry(Identifier entity, Optional<BoolOperand> condition) {
            this.entity = entity;
            if (condition != null) {
                condition.ifPresent(op -> op.validate("condition"));
            }
            this.condition = condition == null ? Optional.empty() : condition;
        }

        public static AddEntry ofPredicate(Identifier entity, Optional<EcsPredicate> predicate) {
            return new AddEntry(entity, predicate.map(BoolOperand::ofPredicate));
        }

        public Identifier entity() {
            return entity;
        }

        public Optional<BoolOperand> condition() {
            return condition;
        }

        public static final Codec<AddEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC
                        .fieldOf("entity")
                        .forGetter(AddEntry::entity),
                BoolOperand.CODEC
                        .optionalFieldOf("condition")
                        .forGetter(AddEntry::condition))
                .apply(instance, AddEntry::new));

        public boolean canAdd(OriginSource source, EcsEntityInstance self) {
            if (condition.isEmpty()) {
                return true;
            }
            CompiledBoolPredicate fn = compiledCondition;
            if (fn == null) {
                fn = PredicateCompiler.compileBoolOperand(condition.get());
                compiledCondition = fn;
            }
            return fn.test(source, self);
        }
    }

    private final List<AddEntry> entries;

    public AddEcsEntitiesComponent(List<AddEntry> entries) {
        this.entries = List.copyOf(entries);
    }

    public List<AddEntry> getEntries() {
        return entries;
    }

    public List<Identifier> getEligibleEntities(OriginSource source, EcsEntityInstance self) {
        List<Identifier> eligible = new ArrayList<>(entries.size());
        for (AddEntry entry : entries) {
            if (entry.canAdd(source, self)) {
                eligible.add(entry.entity());
            }
        }
        return eligible;
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>();
        for (AddEntry entry : entries) {
            entry.condition().ifPresent(op -> op.collectRecheckEvents(events));
        }
        return events;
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

    public boolean canKeep(OriginSource source, EcsEntityInstance self, Identifier childId) {
        boolean matchedEntry = false;
        for (AddEntry entry : entries) {
            if (entry.entity().equals(childId)) {
                matchedEntry = true;
                if (entry.canAdd(source, self)) {
                    return true;
                }
            }
        }
        return !matchedEntry;
    }

    // ──Data────────────────────────────────────────────────────────────────────

    private static final class DataSyncHandler implements SyncHandler<Data> {
        @Override
        public void encode(Data encodable, io.netty.buffer.ByteBuf buf, RegistryAccess access) {
            net.zic.zenithlib.network.ByteBufHelpers.encodeCollection(
                    encodable.addedChildren,
                    buf,
                    net.zic.zenithlib.network.ByteBufHelpers::encodeIdentifier);
        }

        @Override
        public void decode(Data existingEncodable, io.netty.buffer.ByteBuf buf, RegistryAccess access) {
            existingEncodable.addedChildren.clear();
            existingEncodable.addedChildren.addAll(
                    net.zic.zenithlib.network.ByteBufHelpers.decodeArray(
                            buf,
                            net.zic.zenithlib.network.ByteBufHelpers::decodeIdentifier));
        }
    }

    public static final class Data implements EcsComponentData {
        private final Set<Identifier> addedChildren = new HashSet<>();

        public Set<Identifier> getAddedChildren() {
            return Collections.unmodifiableSet(addedChildren);
        }

        public boolean hasAdded(Identifier childId) {
            return addedChildren.contains(childId);
        }

        public void recordAdded(Identifier childId) {
            addedChildren.add(childId);
        }

        public void removeAdded(Identifier childId) {
            addedChildren.remove(childId);
        }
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

    public static MapCodec<AddEcsEntitiesComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                AddEntry.CODEC.listOf()
                        .fieldOf("entries")
                        .forGetter(AddEcsEntitiesComponent::getEntries))
                .apply(instance, AddEcsEntitiesComponent::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "add_ecs_entities");
    }
}
