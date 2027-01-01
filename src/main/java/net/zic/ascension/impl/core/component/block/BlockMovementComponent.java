package net.zic.ascension.impl.core.component.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.impl.core.component.BaseComponent;

@RegisterEcsComponent
public class BlockMovementComponent extends BaseComponent {
    private final float friction;
    private final float speedFactor;
    private final float jumpFactor;

    public BlockMovementComponent(float friction, float speedFactor, float jumpFactor) {
        this.friction = Math.clamp(friction, 0.01f, 1.0f);
        this.speedFactor = Math.clamp(speedFactor, 0.0f, 5.0f);
        this.jumpFactor = Math.clamp(jumpFactor, 0.0f, 5.0f);
    }

    public float getFriction() {
        return friction;
    }

    public float getSpeedFactor() {
        return speedFactor;
    }

    public float getJumpFactor() {
        return jumpFactor;
    }

    @Override
    public MapCodec<BlockMovementComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BlockMovementComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.FLOAT.optionalFieldOf("friction", 0.6f).forGetter(BlockMovementComponent::getFriction),
                Codec.FLOAT.optionalFieldOf("speed_factor", 1.0f).forGetter(BlockMovementComponent::getSpeedFactor),
                Codec.FLOAT.optionalFieldOf("jump_factor", 1.0f).forGetter(BlockMovementComponent::getJumpFactor))
                .apply(instance, BlockMovementComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BlockMovementComponent> streamCodec() {
        return StreamCodec.composite(
                ByteBufCodecs.FLOAT, BlockMovementComponent::getFriction,
                ByteBufCodecs.FLOAT, BlockMovementComponent::getSpeedFactor,
                ByteBufCodecs.FLOAT, BlockMovementComponent::getJumpFactor,
                BlockMovementComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/movement");
    }
}
