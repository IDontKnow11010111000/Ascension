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
public class BlockEntityComponent extends BaseComponent {
    private final boolean tickServer;
    private final boolean tickClient;
    private final int tickInterval;

    public BlockEntityComponent(boolean tickServer, boolean tickClient, int tickInterval) {
        this.tickServer = tickServer;
        this.tickClient = tickClient;
        this.tickInterval = Math.max(1, tickInterval);
    }

    public boolean shouldTickServer() {
        return tickServer;
    }

    public boolean shouldTickClient() {
        return tickClient;
    }

    public int getTickInterval() {
        return tickInterval;
    }

    @Override
    public MapCodec<BlockEntityComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BlockEntityComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("tick_server", false).forGetter(BlockEntityComponent::shouldTickServer),
                Codec.BOOL.optionalFieldOf("tick_client", false).forGetter(BlockEntityComponent::shouldTickClient),
                Codec.INT.optionalFieldOf("tick_interval", 1).forGetter(BlockEntityComponent::getTickInterval))
                .apply(instance, BlockEntityComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BlockEntityComponent> streamCodec() {
        return StreamCodec.composite(
                ByteBufCodecs.BOOL, BlockEntityComponent::shouldTickServer,
                ByteBufCodecs.BOOL, BlockEntityComponent::shouldTickClient,
                ByteBufCodecs.INT, BlockEntityComponent::getTickInterval,
                BlockEntityComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/block_entity");
    }
}
