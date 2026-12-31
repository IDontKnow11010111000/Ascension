package net.zic.ascension.impl.core.predicate.legacy;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.ascension.event.path.PathAddedEvent;
import net.zic.ascension.api.ascension.event.path.PathRemovedEvent;
import net.zic.ascension.api.ascension.event.technique.TechniqueEvent;
import net.zic.ascension.api.ascension.event.physique.PhysiqueChangedEvent;
import net.zic.ascension.api.ascension.event.physique.PhysiqueEvent;
import net.zic.ascension.api.ascension.event.bloodline.BloodlineEvent;
import net.zic.ascension.AscensionCraft;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Collection;
import java.util.Set;

@RegisterEcsPredicate
public class HasPredicate implements BoolPredicate {
    private final Identifier toCheck;
    private String type;
    private static final Set<String> VALID_TYPES = Set.of("path", "technique", "bloodline", "physique", "skill");

    public HasPredicate(Identifier toCheck, String type) {
        this.toCheck = toCheck;
        if (!VALID_TYPES.contains(type)) {
            AscensionCraft.LOGGER.error("Unknown type: '{}' in HasPredicate", type);
        }
        this.type = type;
    }

    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public Identifier getSister() {
        return toCheck;
    }

    public String getType() {
        return type;
    }

    public static MapCodec<HasPredicate> getCodec() {
        return RecordCodecBuilder
                .<HasPredicate>mapCodec(instance -> instance
                        .group(Identifier.CODEC.fieldOf("sister").forGetter(HasPredicate::getSister),
                                Codec.STRING.fieldOf("category")
                                        .forGetter(HasPredicate::getType))
                        .apply(instance, HasPredicate::new));
    }

    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("legacy/has");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        return switch (type) {
            case "technique" -> AscensionOriginSourceHelper.hasTechnique(source, toCheck);
            case "skill" -> AscensionOriginSourceHelper.hasSkill(source, toCheck);
            case "path" -> AscensionOriginSourceHelper.hasPath(source, toCheck);
            case "physique" -> {
                var physique = AscensionOriginSourceHelper.getPhysique(source);
                yield physique != null && toCheck.equals(physique.getPhysiqueId());
            }
            case "bloodline" -> AscensionOriginSourceHelper.hasBloodline(source, toCheck);
            default -> false;
        };
    }

    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return Set.of(
                PathAddedEvent.class,
                PathRemovedEvent.class,
                TechniqueEvent.class,
                PhysiqueChangedEvent.class,
                PhysiqueEvent.class,
                BloodlineEvent.class);
    }
}
