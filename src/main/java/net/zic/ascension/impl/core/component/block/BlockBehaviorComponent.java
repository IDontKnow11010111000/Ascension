package net.zic.ascension.impl.core.component.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.PushReaction;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.impl.core.component.BaseComponent;

import java.util.Locale;

@RegisterEcsComponent
public class BlockBehaviorComponent extends BaseComponent {
    private final boolean randomTicks;
    private final boolean ignitable;
    private final boolean replaceable;
    private final boolean noLootTable;
    private final String soundType;
    private final String pushReaction;

    public BlockBehaviorComponent(
            boolean randomTicks,
            boolean ignitable,
            boolean replaceable,
            boolean noLootTable,
            String soundType,
            String pushReaction) {
        this.randomTicks = randomTicks;
        this.ignitable = ignitable;
        this.replaceable = replaceable;
        this.noLootTable = noLootTable;
        this.soundType = soundType;
        this.pushReaction = pushReaction;
    }

    public boolean hasRandomTicks() {
        return randomTicks;
    }

    public boolean isIgnitable() {
        return ignitable;
    }

    public boolean isReplaceable() {
        return replaceable;
    }

    public boolean hasNoLootTable() {
        return noLootTable;
    }

    public String getSoundType() {
        return soundType;
    }

    public String getPushReaction() {
        return pushReaction;
    }

    public SoundType toVanillaSoundType() {
        return switch (soundType.trim().toLowerCase(Locale.ROOT)) {
            case "wood" -> SoundType.WOOD;
            case "gravel" -> SoundType.GRAVEL;
            case "grass" -> SoundType.GRASS;
            case "metal" -> SoundType.METAL;
            case "glass" -> SoundType.GLASS;
            case "wool" -> SoundType.WOOL;
            case "sand" -> SoundType.SAND;
            case "snow" -> SoundType.SNOW;
            case "amethyst" -> SoundType.AMETHYST;
            case "deepslate" -> SoundType.DEEPSLATE;
            case "crop" -> SoundType.CROP;
            default -> SoundType.STONE;
        };
    }

    public PushReaction toVanillaPushReaction() {
        return switch (pushReaction.trim().toLowerCase(Locale.ROOT)) {
            case "destroy" -> PushReaction.DESTROY;
            case "block" -> PushReaction.BLOCK;
            case "ignore" -> PushReaction.IGNORE;
            case "push_only" -> PushReaction.PUSH_ONLY;
            default -> PushReaction.NORMAL;
        };
    }

    @Override
    public MapCodec<BlockBehaviorComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BlockBehaviorComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("random_ticks", false).forGetter(BlockBehaviorComponent::hasRandomTicks),
                Codec.BOOL.optionalFieldOf("ignitable", false).forGetter(BlockBehaviorComponent::isIgnitable),
                Codec.BOOL.optionalFieldOf("replaceable", false).forGetter(BlockBehaviorComponent::isReplaceable),
                Codec.BOOL.optionalFieldOf("no_loot_table", false).forGetter(BlockBehaviorComponent::hasNoLootTable),
                Codec.STRING.optionalFieldOf("sound_type", "stone").forGetter(BlockBehaviorComponent::getSoundType),
                Codec.STRING.optionalFieldOf("push_reaction", "normal")
                        .forGetter(BlockBehaviorComponent::getPushReaction))
                .apply(instance, BlockBehaviorComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BlockBehaviorComponent> streamCodec() {
        return StreamCodec.composite(
                ByteBufCodecs.BOOL, BlockBehaviorComponent::hasRandomTicks,
                ByteBufCodecs.BOOL, BlockBehaviorComponent::isIgnitable,
                ByteBufCodecs.BOOL, BlockBehaviorComponent::isReplaceable,
                ByteBufCodecs.BOOL, BlockBehaviorComponent::hasNoLootTable,
                ByteBufCodecs.STRING_UTF8, BlockBehaviorComponent::getSoundType,
                ByteBufCodecs.STRING_UTF8, BlockBehaviorComponent::getPushReaction,
                BlockBehaviorComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/behavior");
    }
}
