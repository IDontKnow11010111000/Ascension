package net.zic.ascension.impl.core.predicate.legacy;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.AscensionCraft;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.api.ascension.event.ecs_entity.EcsCultivationEvent;

import java.util.Collection;
import java.util.List;

@RegisterEcsPredicate
public class PathPredicate implements BoolPredicate {
    private final Identifier path;
    private final Integer majorRealm;
    private final Integer minorRealm;

    public PathPredicate(Identifier path, Integer majorRealm, Integer minorRealm) {
        this.path = path;
        this.majorRealm = majorRealm;
        this.minorRealm = minorRealm;
    }

    public Identifier getPath() {
        return path;
    }

    public Integer getMajorRealm() {
        return majorRealm;
    }

    public Integer getMinorRealm() {
        return minorRealm;
    }

    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<PathPredicate> getCodec() {
        return RecordCodecBuilder
                .<PathPredicate>mapCodec(instance -> instance.group(
                        Identifier.CODEC.fieldOf("path").forGetter(PathPredicate::getPath),
                        Codec.INT.fieldOf("major_realm").forGetter(PathPredicate::getMajorRealm),
                        Codec.INT.fieldOf("minor_realm").forGetter(PathPredicate::getMinorRealm))
                        .apply(instance, PathPredicate::new));
    }

    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("legacy/path");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        if (AscensionOriginSourceHelper.getPaths(source).contains(path)) {
            for (var pathInstance : AscensionOriginSourceHelper.getPathInstances(source)) {
                if (path.equals(pathInstance.getPathId())) {
                    if (java.util.Objects.equals(majorRealm, pathInstance.getCurrentMajorRealm())
                            && java.util.Objects.equals(minorRealm, pathInstance.getCurrentMinorRealm())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return List.of(EcsCultivationEvent.class);
    }
}
