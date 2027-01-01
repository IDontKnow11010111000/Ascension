package net.zic.ascension.impl.core.predicate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.NumberPredicate;
import net.zic.ascension.api.ascension.event.ecs_entity.EcsEntityEvent;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@RegisterEcsPredicate
public class ForEachNumberPredicate implements NumberPredicate {

    public enum Mode {
        COUNT("count"),
        SUM("sum"),
        PRODUCT("product"),
        MIN("min"),
        MAX("max"),
        AVG("avg");

        private final String serializedName;

        Mode(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return serializedName;
        }

        public static final Codec<Mode> CODEC = Codec.STRING.comapFlatMap(raw -> {
            String normalized = raw.trim().toLowerCase(Locale.ROOT);
            return switch (normalized) {
                case "count" -> DataResult.success(COUNT);
                case "sum", "add" -> DataResult.success(SUM);
                case "product", "multiply", "mul" -> DataResult.success(PRODUCT);
                case "min" -> DataResult.success(MIN);
                case "max" -> DataResult.success(MAX);
                case "avg", "average", "mean" -> DataResult.success(AVG);
                default -> DataResult.error(() -> "Unknown ForEachEntityNumberPredicate mode: '" + raw + "'");
            };
        }, Mode::serializedName);
    }

    private final Mode mode;
    private final Optional<BoolOperand> filter;
    private final Operand predicate;

    public ForEachNumberPredicate(Mode mode, Optional<BoolOperand> filter, Operand predicate) {
        filter.ifPresent(f -> f.validate("filter"));
        predicate.validate("predicate");
        this.mode = mode;
        this.filter = filter;
        this.predicate = predicate;
    }

    public Mode getMode() {
        return mode;
    }

    public Optional<BoolOperand> getFilter() {
        return filter;
    }

    public Operand getPredicate() {
        return predicate;
    }

    @Override
    public MapCodec<? extends NumberPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<ForEachNumberPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        Mode.CODEC.optionalFieldOf("mode", Mode.SUM)
                                .forGetter(ForEachNumberPredicate::getMode),
                        BoolOperand.CODEC.optionalFieldOf("filter")
                                .forGetter(ForEachNumberPredicate::getFilter),
                        Operand.CODEC.optionalFieldOf("predicate", Operand.ofConstant(1.0D))
                                .forGetter(ForEachNumberPredicate::getPredicate))
                .apply(instance, ForEachNumberPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("for_each_number");
    }

    @Override
    public Number check(OriginSource source, EcsEntityInstance self) {
        if (source == null) {
            return 0.0D;
        }
        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null) {
            return 0.0D;
        }

        List<EcsEntityInstance> entities = List.copyOf(holder.getEcsEntities());
        int matched = 0;
        double acc = switch (mode) {
            case COUNT, SUM, AVG -> 0.0D;
            case PRODUCT -> 1.0D;
            case MIN -> Double.POSITIVE_INFINITY;
            case MAX -> Double.NEGATIVE_INFINITY;
        };

        for (EcsEntityInstance candidate : entities) {
            if (filter.isPresent() && !filter.get().evaluate(source, candidate)) {
                continue;
            }
            matched++;
            if (mode == Mode.COUNT) {
                acc += 1.0D;
                continue;
            }
            double val = predicate.evaluate(source, candidate);
            switch (mode) {
                case SUM, AVG -> acc += val;
                case PRODUCT -> acc *= val;
                case MIN -> acc = Math.min(acc, val);
                case MAX -> acc = Math.max(acc, val);
                default -> {
                }
            }
        }

        if (matched == 0) {
            return 0.0D;
        }
        return switch (mode) {
            case AVG -> acc / matched;
            default -> Double.isFinite(acc) ? acc : 0.0D;
        };
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        Set<Class<? extends OriginSourceEvent>> events = new HashSet<>();
        events.add(EcsEntityEvent.Added.Post.class);
        events.add(EcsEntityEvent.Removed.Post.class);
        filter.ifPresent(f -> f.collectRecheckEvents(events));
        predicate.collectRecheckEvents(events);
        return events;
    }
}
