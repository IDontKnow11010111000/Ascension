package net.zic.ascension.impl.core.component;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.predicate.CompiledBoolPredicate;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;
import net.zic.ascension.impl.core.predicate.BoolOperand;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

@RegisterEcsComponent
public class RequirementComponent implements EcsComponent<RequirementComponent.Data> {

    private static final SerializerHandler<Data> SERIALIZER_HANDLER = new DataSerializerHandler();
    private static final SyncHandler<Data> SYNC_HANDLER = new SyncHandler.UnitSyncHandler<>();

    private final BoolOperand condition;
    private volatile CompiledBoolPredicate compiledCondition;

    public RequirementComponent(BoolOperand condition) {
        if (condition != null) {
            condition.validate("condition");
        }
        this.condition = condition;
    }

    public RequirementComponent(EcsPredicate condition) {
        this(condition != null ? BoolOperand.ofPredicate(condition) : null);
    }

    public BoolOperand getCondition() {
        return condition;
    }

    private CompiledBoolPredicate compiled() {
        CompiledBoolPredicate fn = compiledCondition;
        if (fn == null) {
            fn = PredicateCompiler.compileBoolOperand(condition);
            compiledCondition = fn;
        }
        return fn;
    }

    public boolean isMet(OriginSource source, EcsEntityInstance self) {
        if (source == null || self == null || condition == null) {
            return false;
        }
        return compiled().test(source, self);
    }

    @Override
    public Collection<Class<? extends OriginSourceEvent>> recheckOn() {
        return condition != null ? new HashSet<>(condition.recheckOn()) : Set.of();
    }

    @Override
    public Data newData(RegistryAccess access) {
        return new Data();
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

    public static MapCodec<RequirementComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                BoolOperand.CODEC
                        .fieldOf("condition")
                        .forGetter(RequirementComponent::getCondition))
                .apply(instance, RequirementComponent::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "requirement");
    }
}
