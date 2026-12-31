package net.zic.ascension.impl.core.component.on_added;

import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import com.mojang.datafixers.util.Either;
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
import net.zic.ascension.api.ascension.core.predicate.CompiledDoublePredicate;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;
import net.zic.ascension.impl.core.predicate.Operand;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@RegisterEcsComponent
public class StatGrowthComponent implements EcsComponent<StatGrowthComponent.Data> {

    private static final SerializerHandler<Data> SERIALIZER_HANDLER = new DataSerializerHandler();
    private static final SyncHandler<Data> SYNC_HANDLER = new DataSyncHandler();

    private static final Codec<List<StatEntry>> STAT_LIST_CODEC = Codec.either(
            StatEntry.codec().codec().listOf(),
            StatEntry.codec().codec()).xmap(
                    either -> either.map(list -> list, List::of),
                    list -> list.size() == 1 ? Either.right(list.getFirst()) : Either.left(list));

    public static final class GrowthRule {
        private final Operand predicate;
        private final List<StatEntry> stats;
        private volatile CompiledDoublePredicate compiledPredicate;

        public GrowthRule(Operand predicate, List<StatEntry> stats) {
            this.predicate = predicate;
            this.stats = stats != null ? List.copyOf(stats) : List.of();
        }

        public Operand predicate() {
            return predicate;
        }

        public List<StatEntry> stats() {
            return stats;
        }

        public static final Codec<GrowthRule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Operand.CODEC
                        .fieldOf("predicate")
                        .forGetter(GrowthRule::predicate),
                STAT_LIST_CODEC
                        .fieldOf("stats")
                        .forGetter(GrowthRule::stats))
                .apply(instance, GrowthRule::new));

        public double evaluateScale(OriginSource source, EcsEntityInstance self) {
            if (predicate == null) {
                return 0.0D;
            }
            CompiledDoublePredicate fn = compiledPredicate;
            if (fn == null) {
                fn = PredicateCompiler.compileOperand(predicate);
                compiledPredicate = fn;
            }
            double value = fn.eval(source, self);
            return Double.isFinite(value) ? value : 0.0D;
        }
    }

    private static final Codec<List<GrowthRule>> RULE_LIST_CODEC = Codec.either(
            GrowthRule.CODEC.listOf(),
            GrowthRule.CODEC).xmap(
                    either -> either.map(list -> list, List::of),
                    list -> list.size() == 1 ? Either.right(list.getFirst()) : Either.left(list));

    private final List<GrowthRule> rules;

    public StatGrowthComponent(List<GrowthRule> rules) {
        this.rules = rules != null ? List.copyOf(rules) : List.of();
    }

    public List<GrowthRule> getRules() {
        return rules;
    }

    public static boolean approxEquals(double a, double b) {
        double diff = Math.abs(a - b);
        return diff <= 1e-12 || diff <= 1e-10 * Math.max(Math.abs(a), Math.abs(b));
    }

    private static Identifier ruleOwnerId(Identifier baseId, int index) {
        return baseId.withSuffix("_" + index);
    }

    private static Identifier entryOwnerId(Identifier baseId, int ruleIndex, int entryIndex) {
        return baseId.withSuffix("_" + ruleIndex + "_" + entryIndex);
    }

    public boolean syncStats(OriginSource source, EcsEntityInstance self, Data data) {
        if (source == null || self == null || data == null || rules.isEmpty()) {
            return false;
        }

        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder != null && !holder.hasEcsEntity(self.getEcsEntityId())) {
            return false;
        }

        data.ensureSize(rules.size());
        Identifier baseOwnerId = self.getEcsEntityId();
        boolean anyChanged = false;

        for (int i = 0; i < rules.size(); i++) {
            GrowthRule rule = rules.get(i);
            double newScale = rule.evaluateScale(source, self);

            if (data.isApplied(i) && approxEquals(data.getAppliedScale(i), newScale)) {
                continue;
            }

            List<StatEntry> ruleStats = rule.stats();
            for (int j = 0; j < ruleStats.size(); j++) {
                StatEntry entry = ruleStats.get(j);
                Identifier entryOwner = entryOwnerId(baseOwnerId, i, j);
                if (data.isApplied(i)) {
                    entry.remove(source, entryOwner);
                }
                entry.applyScaled(source, entryOwner, newScale);
            }

            data.setApplied(i, newScale);
            anyChanged = true;
        }

        if (anyChanged) {
            source.updateEntityStatHolder();
        }
        return anyChanged;
    }

    public void removeStats(OriginSource source, EcsEntityInstance self, Data data) {
        if (source == null || self == null) {
            return;
        }

        Identifier baseOwnerId = self.getEcsEntityId();
        for (int i = 0; i < rules.size(); i++) {
            List<StatEntry> ruleStats = rules.get(i).stats();
            for (int j = 0; j < ruleStats.size(); j++) {
                ruleStats.get(j).remove(source, entryOwnerId(baseOwnerId, i, j));
            }
        }
        source.updateEntityStatHolder();

        if (data != null) {
            data.clearAll();
        }
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        if (rules.isEmpty()) {
            return List.of();
        }
        Set<Class<? extends OriginSourceEvent>> events = new LinkedHashSet<>();
        for (GrowthRule rule : rules) {
            if (rule.predicate() != null) {
                events.addAll(rule.predicate().recheckOn());
            }
        }
        return List.copyOf(events);
    }

    @Override
    public Data newData(RegistryAccess access) {
        return new Data(rules.size());
    }

    @Override
    public SerializerHandler<Data> serializerHandler() {
        return SERIALIZER_HANDLER;
    }

    @Override
    public SyncHandler<Data> syncHandler() {
        return SYNC_HANDLER;
    }

    public static final class Data implements EcsComponentData {
        private final List<Boolean> applied = new ArrayList<>();
        private final List<Double> appliedScales = new ArrayList<>();

        public Data() {
        }

        public Data(int initialSize) {
            ensureSize(initialSize);
        }

        public void ensureSize(int size) {
            while (applied.size() < size) {
                applied.add(false);
                appliedScales.add(0.0D);
            }
        }

        public boolean isApplied(int index) {
            return index >= 0 && index < applied.size() && applied.get(index);
        }

        public double getAppliedScale(int index) {
            return (index >= 0 && index < appliedScales.size()) ? appliedScales.get(index) : 0.0D;
        }

        public boolean isApplied() {
            return isApplied(0);
        }

        public double getAppliedScale() {
            return getAppliedScale(0);
        }

        public void setApplied(int index, double scale) {
            ensureSize(index + 1);
            applied.set(index, true);
            appliedScales.set(index, scale);
        }

        public void clearAll() {
            applied.clear();
            appliedScales.clear();
        }
    }

    private static final class DataSyncHandler implements SyncHandler<Data> {
        @Override
        public void encode(Data encodable, ByteBuf buf, RegistryAccess access) {
            int count = encodable.applied.size();
            buf.writeInt(count);
            for (int i = 0; i < count; i++) {
                buf.writeBoolean(encodable.applied.get(i));
                buf.writeDouble(encodable.appliedScales.get(i));
            }
        }

        @Override
        public void decode(Data existingEncodable, ByteBuf buf, RegistryAccess access) {
            existingEncodable.clearAll();
            int count = buf.readInt();
            for (int i = 0; i < count; i++) {
                boolean isApplied = buf.readBoolean();
                double scale = buf.readDouble();
                existingEncodable.applied.add(isApplied);
                existingEncodable.appliedScales.add(scale);
            }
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

    @Override
    public MapCodec<? extends EcsComponent<Data>> codec() {
        return getCodec();
    }

    public static MapCodec<StatGrowthComponent> getCodec() {
        MapCodec<StatGrowthComponent> listCodec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                GrowthRule.CODEC.listOf()
                        .fieldOf("entries")
                        .forGetter(StatGrowthComponent::getRules))
                .apply(instance, StatGrowthComponent::new));

        MapCodec<StatGrowthComponent> singleCodec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Operand.CODEC
                        .fieldOf("predicate")
                        .forGetter(comp -> comp.getRules().getFirst().predicate()),
                STAT_LIST_CODEC
                        .fieldOf("stats")
                        .forGetter(comp -> comp.getRules().getFirst().stats()))
                .apply(instance,
                        (predicate, stats) -> new StatGrowthComponent(List.of(new GrowthRule(predicate, stats)))));

        return Codec.mapEither(listCodec, singleCodec).xmap(
                either -> either.map(comp -> comp, comp -> comp),
                comp -> comp.getRules().size() == 1 ? Either.right(comp) : Either.left(comp));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "on_added/stat_growth");
    }
}
