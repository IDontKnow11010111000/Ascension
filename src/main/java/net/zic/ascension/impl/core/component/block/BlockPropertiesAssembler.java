package net.zic.ascension.impl.core.component.block;

import net.zic.ascension.common.blocks.EcsBlockEntity;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.common.blocks.EcsBlock;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public final class BlockPropertiesAssembler {
    private BlockPropertiesAssembler() {
    }

    public static BlockBehaviour.Properties assemble(EcsEntity entity) {
        return configure(BlockBehaviour.Properties.of(), entity);
    }

    public static Block applyTo(
            BlockBehaviour.Properties props,
            EcsEntity entity,
            Identifier entityId,
            Supplier<? extends BlockEntityType<? extends EcsBlockEntity>> blockEntityType) {
        BlockBehaviour.Properties configured = configure(props, entity);
        Optional<BlockEntityComponent> beOpt = entity.getComponent(BlockEntityComponent.class,
                BlockEntityComponent.getIdentifier());
        boolean tickServer = beOpt.map(BlockEntityComponent::shouldTickServer).orElse(false);
        boolean tickClient = beOpt.map(BlockEntityComponent::shouldTickClient).orElse(false);
        List<BlockStatePropertiesComponent.PropertyEntry> entries = entity
                .getComponent(BlockStatePropertiesComponent.class, BlockStatePropertiesComponent.getIdentifier())
                .map(BlockStatePropertiesComponent::getProperties)
                .orElse(List.of());
        return EcsBlock.createWithProperties(configured, entityId, blockEntityType, tickServer, tickClient, entries);
    }

    public static BlockBehaviour.Properties configure(BlockBehaviour.Properties props, EcsEntity entity) {
        Optional<BlockStrengthComponent> strengthOpt = entity.getComponent(BlockStrengthComponent.class,
                BlockStrengthComponent.getIdentifier());
        if (strengthOpt.isPresent()) {
            BlockStrengthComponent s = strengthOpt.get();
            props = s.isInstabreak()
                    ? props.instabreak()
                    : props.strength(s.getDestroyTime(), s.getExplosionResistance());
            if (s.requiresCorrectTool()) {
                props = props.requiresCorrectToolForDrops();
            }
        } else {
            props = props.strength(1.5f, 6.0f);
        }

        Optional<BlockCollisionComponent> collisionOpt = entity.getComponent(BlockCollisionComponent.class,
                BlockCollisionComponent.getIdentifier());
        if (collisionOpt.isPresent()) {
            BlockCollisionComponent c = collisionOpt.get();
            if (c.hasNoCollision()) {
                props = props.noCollision();
            }
            if (c.hasNoOcclusion()) {
                props = props.noOcclusion();
            }
            if (c.isForceSolid()) {
                props = props.forceSolidOn();
            }
            if (c.hasDynamicShape()) {
                props = props.dynamicShape();
            }
        }

        Optional<BlockMovementComponent> movementOpt = entity.getComponent(BlockMovementComponent.class,
                BlockMovementComponent.getIdentifier());
        if (movementOpt.isPresent()) {
            BlockMovementComponent m = movementOpt.get();
            props = props.friction(m.getFriction())
                    .speedFactor(m.getSpeedFactor())
                    .jumpFactor(m.getJumpFactor());
        }

        Optional<BlockLightComponent> lightOpt = entity.getComponent(BlockLightComponent.class,
                BlockLightComponent.getIdentifier());
        if (lightOpt.isPresent()) {
            BlockLightComponent l = lightOpt.get();
            int level = l.getLightLevel();
            if (level > 0) {
                if (l.getStateProperty().isPresent()) {
                    String propName = l.getStateProperty().get();
                    props = props.lightLevel(state -> {
                        for (Property<?> prop : state.getProperties()) {
                            if (prop.getName().equals(propName)) {
                                if (prop instanceof BooleanProperty boolProp) {
                                    return state.getValue(boolProp) ? level : 0;
                                }
                                if (prop instanceof IntegerProperty intProp) {
                                    return state.getValue(intProp) > 0 ? level : 0;
                                }
                                return level;
                            }
                        }
                        return level;
                    });
                } else {
                    props = props.lightLevel(state -> level);
                }
            }
        }

        Optional<BlockOffsetComponent> offsetOpt = entity.getComponent(BlockOffsetComponent.class,
                BlockOffsetComponent.getIdentifier());
        if (offsetOpt.isPresent()) {
            props = props.offsetType(offsetOpt.get().toVanillaOffsetType());
        }

        Optional<BlockBehaviorComponent> behaviorOpt = entity.getComponent(BlockBehaviorComponent.class,
                BlockBehaviorComponent.getIdentifier());
        if (behaviorOpt.isPresent()) {
            BlockBehaviorComponent b = behaviorOpt.get();
            if (b.hasRandomTicks()) {
                props = props.randomTicks();
            }
            if (b.isIgnitable()) {
                props = props.ignitedByLava();
            }
            if (b.isReplaceable()) {
                props = props.replaceable();
            }
            if (b.hasNoLootTable()) {
                props = props.noLootTable();
            }
            props = props.sound(b.toVanillaSoundType())
                    .pushReaction(b.toVanillaPushReaction());
        }

        return props;
    }
}
