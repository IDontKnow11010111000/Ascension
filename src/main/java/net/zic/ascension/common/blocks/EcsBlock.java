package net.zic.ascension.common.blocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.common.data_components.OriginSourceItemData;
import net.zic.ascension.impl.core.component.block.BlockStatePropertiesComponent;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

public class EcsBlock extends BaseEntityBlock {
    public static final MapCodec<EcsBlock> CODEC = simpleCodec(
            props -> new EcsBlock(props, null, () -> null));

    private static final ThreadLocal<List<BlockStatePropertiesComponent.PropertyEntry>> PENDING_PROPERTIES = ThreadLocal
            .withInitial(List::of);

    private final Identifier ecsEntityId;
    private final Supplier<? extends BlockEntityType<? extends EcsBlockEntity>> blockEntityType;
    private final boolean tickServer;
    private final boolean tickClient;
    private Map<String, Property<?>> dynamicProperties;

    public static EcsBlock createWithProperties(
            Properties properties,
            Identifier ecsEntityId,
            Supplier<? extends BlockEntityType<? extends EcsBlockEntity>> blockEntityType,
            boolean tickServer,
            boolean tickClient,
            List<BlockStatePropertiesComponent.PropertyEntry> entries) {
        PENDING_PROPERTIES.set(entries != null ? entries : List.of());
        try {
            return new EcsBlock(properties, ecsEntityId, blockEntityType, tickServer, tickClient);
        } finally {
            PENDING_PROPERTIES.remove();
        }
    }

    public EcsBlock(
            Properties properties,
            Identifier ecsEntityId,
            Supplier<? extends BlockEntityType<? extends EcsBlockEntity>> blockEntityType) {
        this(properties, ecsEntityId, blockEntityType, false, false);
    }

    public EcsBlock(
            Properties properties,
            Identifier ecsEntityId,
            Supplier<? extends BlockEntityType<? extends EcsBlockEntity>> blockEntityType,
            boolean tickServer,
            boolean tickClient) {
        super(properties);
        this.ecsEntityId = ecsEntityId;
        this.blockEntityType = blockEntityType;
        this.tickServer = tickServer;
        this.tickClient = tickClient;

        if (this.dynamicProperties == null) {
            this.dynamicProperties = Map.of();
        }

        List<BlockStatePropertiesComponent.PropertyEntry> entries = PENDING_PROPERTIES.get();
        if (!entries.isEmpty()) {
            BlockState defaultState = this.stateDefinition.any();
            for (BlockStatePropertiesComponent.PropertyEntry entry : entries) {
                String key = entry.name().trim().toLowerCase(Locale.ROOT);
                Property<?> prop = this.dynamicProperties.get(key);
                if (prop != null && entry.defaultValue().isPresent()) {
                    defaultState = applyDefaultValue(defaultState, prop, entry.defaultValue().get());
                }
            }
            this.registerDefaultState(defaultState);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        List<BlockStatePropertiesComponent.PropertyEntry> entries = PENDING_PROPERTIES.get();
        if (entries.isEmpty()) {
            this.dynamicProperties = Map.of();
            return;
        }
        Map<String, Property<?>> built = new LinkedHashMap<>(entries.size());
        for (BlockStatePropertiesComponent.PropertyEntry entry : entries) {
            String key = entry.name().trim().toLowerCase(Locale.ROOT);
            Property<?> prop = entry.toVanillaProperty();
            builder.add(prop);
            built.put(key, prop);
        }
        this.dynamicProperties = Map.copyOf(built);
    }

    private static BlockState applyDefaultValue(BlockState state, Property<?> prop, String rawDefault) {
        String clean = rawDefault.trim().toLowerCase(Locale.ROOT);
        if (prop instanceof BooleanProperty boolProp) {
            return state.setValue(boolProp, Boolean.parseBoolean(clean));
        }
        if (prop instanceof IntegerProperty intProp) {
            try {
                int parsed = Integer.parseInt(clean);
                if (intProp.getPossibleValues().contains(parsed)) {
                    return state.setValue(intProp, parsed);
                }
            } catch (NumberFormatException ignored) {
            }
            return state;
        }
        if (prop instanceof BlockStatePropertiesComponent.DynamicStringProperty strProp) {
            return strProp.getValue(clean).map(val -> state.setValue(strProp, val)).orElse(state);
        }
        return state;
    }

    public @Nullable Property<?> getDynamicProperty(String name) {
        return dynamicProperties.get(name.trim().toLowerCase(Locale.ROOT));
    }

    public Identifier getEcsEntityId() {
        return ecsEntityId;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        BlockEntityType<? extends EcsBlockEntity> type = blockEntityType.get();
        return type != null ? type.create(pos, state) : null;
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level,
            BlockState state,
            BlockEntityType<T> type) {
        BlockEntityType<? extends EcsBlockEntity> expected = blockEntityType.get();
        if (expected == null) {
            return null;
        }
        if (level.isClientSide()) {
            return tickClient ? createTickerHelper(type, expected, EcsBlockEntity::clientTick) : null;
        }
        return tickServer ? createTickerHelper(type, expected, EcsBlockEntity::serverTick) : null;
    }

    @Override
    public void setPlacedBy(
            Level level,
            BlockPos pos,
            BlockState state,
            @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EcsBlockEntity ecsBe) {
            OriginSourceItemData itemData = stack.get(OriginSourceItemData.TYPE.get());
            if (itemData != null && !itemData.isEmpty()) {
                OriginSource target = ecsBe.getOriginSource();
                itemData.applyTo(target, level.registryAccess());
                AscensionOriginSourceHelper.initializeSync(target);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof EcsBlockEntity ecsBe) {
            return ecsBe.use(level, player, InteractionHand.MAIN_HAND, hit);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof EcsBlockEntity ecsBe) {
            InteractionResult result = ecsBe.use(level, player, hand, hit);
            if (result.consumesAction()) {
                return result;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }
}
