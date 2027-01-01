package net.zic.ascension.impl.core.predicate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@RegisterEcsPredicate
public class SelfIdPredicate implements BoolPredicate {
    private final Optional<Identifier> id;
    private final Optional<String> prefix;

    public SelfIdPredicate(Optional<Identifier> id, Optional<String> prefix) {
        this.id = id;
        this.prefix = prefix;
    }

    public Optional<Identifier> getId() {
        return id;
    }

    public Optional<String> getPrefix() {
        return prefix;
    }

    @Override
    public MapCodec<? extends BoolPredicate> codec() {
        return getCodec();
    }

    public static MapCodec<SelfIdPredicate> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        Identifier.CODEC.optionalFieldOf("id")
                                .forGetter(SelfIdPredicate::getId),
                        Codec.STRING.optionalFieldOf("prefix")
                                .forGetter(SelfIdPredicate::getPrefix))
                .apply(instance, SelfIdPredicate::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("self_id");
    }

    @Override
    public Boolean check(OriginSource source, EcsEntityInstance self) {
        if (self == null) {
            return false;
        }
        Identifier entityId = self.getEcsEntityId();
        if (id.isPresent() && !entityId.equals(id.get())) {
            return false;
        }
        if (prefix.isPresent() && !entityId.toString().startsWith(prefix.get())) {
            return false;
        }
        return id.isPresent() || prefix.isPresent();
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return List.of();
    }
}
