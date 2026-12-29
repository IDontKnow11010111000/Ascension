package net.zic.ascension.impl.core.predicate.legacy;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.neoforged.bus.api.Event;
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
public class HasPredicate implements EcsPredicate {
    private final Identifier toCheck;
    private String type;

    public HasPredicate(Identifier toCheck, String type) {
        this.toCheck = toCheck;
        if (type == "path" || type == "technique" || type == "bloodline" || type == "physique") {
            AscensionCraft.LOGGER.error("Unknown type: '" + type + "' in HasPredicate");
        }
        this.type = type;
    }

    public MapCodec<? extends EcsPredicate> codec() {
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
                                Codec.STRING.fieldOf("type")
                                        .forGetter(HasPredicate::getType))
                        .apply(instance, HasPredicate::new));
    }

    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("has_predicate");
    }

    public Boolean check(OriginSource source, EcsEntityInstance self) {
        if (type == "technique") {
            return AscensionOriginSourceHelper.hasTechnique(source, toCheck);
        }
        if (type == "path") {
            return AscensionOriginSourceHelper.hasPath(source, toCheck);
        }
        if (type == "physique") {
            return AscensionOriginSourceHelper.getPhysique(source).getPhysiqueId() == toCheck;
        }
        if (type == "bloodline") {
            return AscensionOriginSourceHelper.hasBloodline(source, toCheck);
        }

        return false;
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
