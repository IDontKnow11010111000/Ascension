package net.zic.ascension.impl.core.component.item;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.BaseComponent;

import java.util.Optional;

/**
 * The base componet type, which contains things all components share
 */
@RegisterEcsComponent
public class ItemRequirementComponent
        extends BaseComponent {
    private final Optional<EcsPredicate> predicate;

    public ItemRequirementComponent(Optional<EcsPredicate> predicate) {
        if (predicate.isPresent() && predicate.get() instanceof BoolPredicate) {
            AscensionCraft.LOGGER
                    .error("Predicate should be a BoolPredicate, but is a different predicate type: "
                            + predicate.get().identifier()
                            + "\nThis component (" + identifier() + ") will always allow adding.");
            this.predicate = Optional.empty();
        } else {
            this.predicate = predicate;
        }
    }

    public Boolean check(OriginSource source, EcsEntityInstance self) {
        if (predicate.isPresent()) {
            return ((BoolPredicate) predicate.get()).check(source, self);
        } else {
            return true;
        }
    }

    public Optional<EcsPredicate> getPredicate() {
        return predicate;
    }

    private static final MapCodec<ItemRequirementComponent> CODEC = RecordCodecBuilder
            .<ItemRequirementComponent>mapCodec(
                    instance -> instance.group(
                            EcsPredicate.CODEC.optionalFieldOf("predicate")
                                    .forGetter(ItemRequirementComponent::getPredicate))
                            .apply(instance, ItemRequirementComponent::new));

    @Override
    public MapCodec<ItemRequirementComponent> codec() {
        return getCodec();
    }

    public static MapCodec<ItemRequirementComponent> getCodec() {
        return CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, ItemRequirementComponent> streamCodec() {
        return StreamCodec.composite(
                ByteBufCodecs.optional(ByteBufCodecs.fromCodec(EcsPredicate.CODEC)),
                ItemRequirementComponent::getPredicate,
                ItemRequirementComponent::new);
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item_requirement");
    }
}
