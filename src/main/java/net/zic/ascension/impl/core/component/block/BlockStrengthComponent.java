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
public class BlockStrengthComponent extends BaseComponent {
    private final float destroyTime;
    private final float explosionResistance;
    private final boolean instabreak;
    private final boolean requiresCorrectTool;

    public BlockStrengthComponent(
            float destroyTime,
            float explosionResistance,
            boolean instabreak,
            boolean requiresCorrectTool) {
        this.instabreak = instabreak;
        this.destroyTime = instabreak ? 0.0f : Math.max(-1.0f, destroyTime);
        this.explosionResistance = instabreak ? 0.0f : Math.max(0.0f, explosionResistance);
        this.requiresCorrectTool = !instabreak && requiresCorrectTool;
    }

    public float getDestroyTime() {
        return destroyTime;
    }

    public float getExplosionResistance() {
        return explosionResistance;
    }

    public boolean isInstabreak() {
        return instabreak;
    }

    public boolean requiresCorrectTool() {
        return requiresCorrectTool;
    }

    @Override
    public MapCodec<BlockStrengthComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BlockStrengthComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.FLOAT.optionalFieldOf("destroy_time", 1.5f).forGetter(BlockStrengthComponent::getDestroyTime),
                Codec.FLOAT.optionalFieldOf("explosion_resistance", 6.0f)
                        .forGetter(BlockStrengthComponent::getExplosionResistance),
                Codec.BOOL.optionalFieldOf("instabreak", false).forGetter(BlockStrengthComponent::isInstabreak),
                Codec.BOOL.optionalFieldOf("requires_correct_tool", false)
                        .forGetter(BlockStrengthComponent::requiresCorrectTool))
                .apply(instance, BlockStrengthComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BlockStrengthComponent> streamCodec() {
        return StreamCodec.composite(
                ByteBufCodecs.FLOAT, BlockStrengthComponent::getDestroyTime,
                ByteBufCodecs.FLOAT, BlockStrengthComponent::getExplosionResistance,
                ByteBufCodecs.BOOL, BlockStrengthComponent::isInstabreak,
                ByteBufCodecs.BOOL, BlockStrengthComponent::requiresCorrectTool,
                BlockStrengthComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/strength");
    }
}
