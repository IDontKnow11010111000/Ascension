package net.zic.ascension.impl.core.component.item;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.CompiledBoolPredicate;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.BaseComponent;
import net.zic.ascension.impl.core.predicate.BoolOperand;

import java.util.Optional;

@RegisterEcsComponent
public class ItemRequirementComponent
        extends BaseComponent {
    private final Optional<BoolOperand> predicate;
    private volatile CompiledBoolPredicate compiledPredicate;

    public ItemRequirementComponent(Optional<BoolOperand> predicate) {
        if (predicate != null) {
            predicate.ifPresent(op -> op.validate("predicate"));
        }
        this.predicate = predicate == null ? Optional.empty() : predicate;
    }

    public Boolean check(OriginSource source, EcsEntityInstance self) {
        if (predicate.isEmpty()) {
            return true;
        }
        CompiledBoolPredicate fn = compiledPredicate;
        if (fn == null) {
            fn = PredicateCompiler.compileBoolOperand(predicate.get());
            compiledPredicate = fn;
        }
        return fn.test(source, self);
    }

    public Optional<BoolOperand> getPredicate() {
        return predicate;
    }

    private static final MapCodec<ItemRequirementComponent> CODEC = RecordCodecBuilder
            .<ItemRequirementComponent>mapCodec(
                    instance -> instance.group(
                            BoolOperand.CODEC.optionalFieldOf("predicate")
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
                ByteBufCodecs.optional(ByteBufCodecs.fromCodec(BoolOperand.CODEC)),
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
