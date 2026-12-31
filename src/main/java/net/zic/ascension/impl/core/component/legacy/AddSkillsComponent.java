package net.zic.ascension.impl.core.component.legacy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;
import net.zic.zenithlib.network.ByteBufHelpers;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Grants legacy skills when this entity is active and each entry's EcsPredicate
 * passes.
 * Tracks granted skill IDs in Data so they are revoked when predicates fail or
 * this entity is removed.
 */
@RegisterEcsComponent
public class AddSkillsComponent implements EcsComponent<AddSkillsComponent.Data> {

    private static final SerializerHandler<Data> SERIALIZER_HANDLER = new DataSerializerHandler();
    private static final SyncHandler<Data> SYNC_HANDLER = new DataSyncHandler();

    public record AddSkillEntry(Identifier skill, Optional<EcsPredicate> condition) {
        public static final Codec<AddSkillEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC
                        .fieldOf("skill")
                        .forGetter(AddSkillEntry::skill),
                EcsPredicate.CODEC
                        .optionalFieldOf("condition")
                        .forGetter(AddSkillEntry::condition))
                .apply(instance, AddSkillEntry::new));

        public boolean canAdd(OriginSource source, EcsEntityInstance self) {
            return condition
                    .map(predicate -> Boolean.TRUE.equals(predicate.check(source, self)))
                    .orElse(true);
        }
    }

    private final List<AddSkillEntry> entries;

    public AddSkillsComponent(List<AddSkillEntry> entries) {
        this.entries = List.copyOf(entries);
    }

    public List<AddSkillEntry> getEntries() {
        return entries;
    }

    /**
     * Returns all skill Identifiers whose predicates currently pass.
     */
    public List<Identifier> getEligibleSkills(OriginSource source, EcsEntityInstance self) {
        return entries.stream()
                .filter(entry -> entry.canAdd(source, self))
                .map(AddSkillEntry::skill)
                .toList();
    }

    /**
     * Returns true if at least one entry targeting {@code skillId} currently passes
     * its condition (OR semantics for duplicate skill entries).
     */
    public boolean canKeep(OriginSource source, EcsEntityInstance self, Identifier skillId) {
        boolean matchedEntry = false;
        for (AddSkillEntry entry : entries) {
            if (entry.skill().equals(skillId)) {
                matchedEntry = true;
                if (entry.canAdd(source, self)) {
                    return true;
                }
            }
        }
        return !matchedEntry;
    }

    /**
     * Synchronizes granted skills with current predicate states (adds newly
     * eligible skills
     * and revokes previously granted skills whose conditions no longer pass).
     *
     * @return true if any skill was added or removed
     */
    public boolean syncSkills(OriginSource source, EcsEntityInstance self, Data data) {
        if (source == null || self == null || data == null) {
            return false;
        }

        boolean mutated = false;

        // 1. Revoke skills whose entries no longer pass
        Identifier ownerId = self.getEcsEntityId();
        for (Identifier existingSkill : List.copyOf(data.getAddedSkills())) {
            if (!canKeep(source, self, existingSkill)) {
                data.removeAdded(existingSkill);
                AscensionOriginSourceHelper.removeSkill(source, existingSkill, ownerId);
                mutated = true;
            }
        }

        // 2. Grant newly eligible skills
        for (Identifier eligibleSkill : getEligibleSkills(source, self)) {
            if (!data.hasAdded(eligibleSkill)) {
                if (AscensionOriginSourceHelper.addSkill(source, eligibleSkill, ownerId)) {
                    data.recordAdded(eligibleSkill);
                    mutated = true;
                }
            }
        }

        return mutated;
    }

    /**
     * Revokes all skills currently tracked as granted by this component instance.
     */
    public void revokeAll(OriginSource source, Identifier ownerId, Data data) {
        if (source == null || data == null) {
            return;
        }
        for (Identifier skillId : List.copyOf(data.getAddedSkills())) {
            data.removeAdded(skillId);
            AscensionOriginSourceHelper.removeSkill(source, skillId, ownerId);
        }
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>();
        for (AddSkillEntry entry : entries) {
            entry.condition().ifPresent(predicate -> {
                for (Class<? extends OriginSourceEvent> eventClass : predicate.recheckOn()) {
                    events.add(eventClass);
                }
            });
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

    // ──Data────────────────────────────────────────────────────────────────────

    private static final class DataSyncHandler implements SyncHandler<Data> {
        @Override
        public void encode(Data encodable, ByteBuf buf, RegistryAccess access) {
            ByteBufHelpers.encodeCollection(
                    encodable.addedSkills,
                    buf,
                    ByteBufHelpers::encodeIdentifier);
        }

        @Override
        public void decode(Data existingEncodable, ByteBuf buf, RegistryAccess access) {
            existingEncodable.addedSkills.clear();
            existingEncodable.addedSkills.addAll(
                    ByteBufHelpers.decodeArray(
                            buf,
                            ByteBufHelpers::decodeIdentifier));
        }
    }

    public static final class Data implements EcsComponentData {
        private final Set<Identifier> addedSkills = new HashSet<>();

        public Set<Identifier> getAddedSkills() {
            return Collections.unmodifiableSet(addedSkills);
        }

        public boolean hasAdded(Identifier skillId) {
            return addedSkills.contains(skillId);
        }

        public void recordAdded(Identifier skillId) {
            addedSkills.add(skillId);
        }

        public void removeAdded(Identifier skillId) {
            addedSkills.remove(skillId);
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

    public static MapCodec<AddSkillsComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                AddSkillEntry.CODEC.listOf()
                        .fieldOf("entries")
                        .forGetter(AddSkillsComponent::getEntries))
                .apply(instance, AddSkillsComponent::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "legacy/add_skills");
    }
}
