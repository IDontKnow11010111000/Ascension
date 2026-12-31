package net.zic.ascension.impl.core.predicate.legacy;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.path.Path;
import net.zic.ascension.api.ascension.core.path.PathInstance;
import net.zic.ascension.api.ascension.core.predicate.NumberPredicate;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.ascension.event.ecs_entity.EcsCultivationEvent;
import net.zic.ascension.impl.core.path.simple.SimplePathData;

import java.util.Collection;
import java.util.List;

@RegisterEcsPredicate
public class PathStageNumberPredicate implements NumberPredicate {

    private final Identifier path;

    public PathStageNumberPredicate(Identifier path) {
        this.path = path;
    }

    public Identifier getPath() {
        return path;
    }

    @Override
    public MapCodec<? extends NumberPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<PathStageNumberPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(Identifier.CODEC.fieldOf("path")
                        .forGetter(PathStageNumberPredicate::getPath))
                .apply(instance, PathStageNumberPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("legacy/path_stage_number");
    }

    @Override
    public Number check(OriginSource source, EcsEntityInstance self) {
        if (source == null || path == null) {
            return 0;
        }
        PathInstance<?> instance = AscensionOriginSourceHelper.getPathInstance(source, path);
        if (instance == null || instance.getCurrentMajorRealm() < 0) {
            return 0;
        }
        Path<?> pathDefinition = instance.getPath();
        int majorRealm = instance.getCurrentMajorRealm();
        int count = Math.max(0, instance.getCurrentMinorRealm());
        for (int major = 0; major < majorRealm; major++) {
            count += pathDefinition.getMaxMinorRealm(major) + 1;
            if (instance.getData() instanceof SimplePathData simpleData) {
                count += simpleData.completedMinorRealm(major);
            }
        }
        return count;
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return List.of(EcsCultivationEvent.class);
    }
}
