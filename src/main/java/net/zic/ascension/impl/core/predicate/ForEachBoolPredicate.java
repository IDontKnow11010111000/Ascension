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
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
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
public class ForEachBoolPredicate implements BoolPredicate {

    public enum Mode {
        ANY("any"),
        ALL("all"),
        NONE("none"),
        ONE("one");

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
                case "any", "exists" -> DataResult.success(ANY);
                case "all", "for_all", "every" -> DataResult.success(ALL);
                case "none", "not_exists" -> DataResult.success(NONE);
                case "one", "exactly_one" -> DataResult.success(ONE);
                default -> DataResult.error(() -> "Unknown ForEachBoolPredicate mode: '" + raw + "'");
            };
        }, Mode::serializedName);
    }

    private final Mode mode;
    private final Optional<BoolOperand> filter;
    private final BoolOperand predicate;

    public ForEachBoolPredicate(Mode mode, Optional<BoolOperand> filter, BoolOperand predicate) {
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

    public BoolOperand getPredicate() {
        return predicate;
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<ForEachBoolPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        Mode.CODEC.optionalFieldOf("mode", Mode.ANY)
                                .forGetter(ForEachBoolPredicate::getMode),
                        BoolOperand.CODEC.optionalFieldOf("filter")
                                .forGetter(ForEachBoolPredicate::getFilter),
                        BoolOperand.CODEC.fieldOf("predicate")
                                .forGetter(ForEachBoolPredicate::getPredicate))
                .apply(instance, ForEachBoolPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("for_each_bool");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        if (source == null) {
            return mode == Mode.ALL || mode == Mode.NONE;
        }
        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null) {
            return mode == Mode.ALL || mode == Mode.NONE;
        }

        List<EcsEntityInstance> entities = List.copyOf(holder.getEcsEntities());
        int matchCount = 0;

        for (EcsEntityInstance candidate : entities) {
            if (filter.isPresent() && !filter.get().evaluate(source, candidate)) {
                continue;
            }
            boolean passed = predicate.evaluate(source, candidate);
            switch (mode) {
                case ANY -> {
                    if (passed) {
                        return true;
                    }
                }
                case ALL -> {
                    if (!passed) {
                        return false;
                    }
                }
                case NONE -> {
                    if (passed) {
                        return false;
                    }
                }
                case ONE -> {
                    if (passed) {
                        matchCount++;
                        if (matchCount > 1) {
                            return false;
                        }
                    }
                }
            }
        }

        return switch (mode) {
            case ANY -> false;
            case ALL, NONE -> true;
            case ONE -> matchCount == 1;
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
