package net.zic.ascension.impl.datapack.component;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import net.zic.ascension.AscensionCraft;
import net.minecraft.resources.Identifier;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.core.component.RegistrationComponent;

public class RegistrationComponentType extends EcsComponentType {
    public static Identifier IDENTIFIER = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "name_component");

    @Override
    public MapCodec<RegistrationComponent> codec() {
        return RecordCodecBuilder
                .<RegistrationComponent>mapCodec(
                        instance -> instance.group(
                                Codec.list(Identifier.CODEC).fieldOf("registration_order")
                                        .forGetter(RegistrationComponent::getRegistrationOrder))
                                .apply(instance, RegistrationComponent::new));
    }
}
