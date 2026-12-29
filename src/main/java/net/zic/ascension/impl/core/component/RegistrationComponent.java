package net.zic.ascension.impl.core.component;

import net.minecraft.network.codec.ByteBufCodecs;
import com.google.gson.JsonElement;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;

import java.util.List;

/**
 * The base componet type, which contains things all components share
 */
@RegisterEcsComponent
public class RegistrationComponent
        extends BaseComponent {
    private final List<Identifier> registrationOrder;

    public RegistrationComponent(List<Identifier> registrationOrder) {
        this.registrationOrder = registrationOrder;
    }

    public List<Identifier> getRegistrationOrder() {
        return registrationOrder;
    }

    @Override
    public MapCodec<RegistrationComponent> codec() {
        return getCodec();
    }

    public static MapCodec<RegistrationComponent> getCodec() {
        return RecordCodecBuilder
                .<RegistrationComponent>mapCodec(
                        instance -> instance.group(
                                Codec.list(Identifier.CODEC).fieldOf("system_order")
                                        .forGetter(RegistrationComponent::getRegistrationOrder))
                                .apply(instance, RegistrationComponent::new));
    }

    public StreamCodec<RegistryFriendlyByteBuf, RegistrationComponent> streamCodec() {
        return StreamCodec.composite(Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()),
                RegistrationComponent::getRegistrationOrder, RegistrationComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "registration_component");
    }
}
