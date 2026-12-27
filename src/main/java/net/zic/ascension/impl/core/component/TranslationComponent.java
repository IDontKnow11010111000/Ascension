package net.zic.ascension.impl.core.component;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;

import java.util.Map;
import java.util.HashMap;

/**
 * The base componet type, which contains things all components share
 */
@RegisterEcsComponent
public class TranslationComponent
        extends BaseComponent {
    private final Map<String, Map<String, Component>> translations;

    public TranslationComponent(Map<String, Map<String, Component>> translations) {
        this.translations = translations;
    }

    @Override
    public MapCodec<TranslationComponent> codec() {
        return getCodec();
    }

    public static MapCodec<TranslationComponent> getCodec() {
        return RecordCodecBuilder
                .<TranslationComponent>mapCodec(
                        instance -> instance.group(
                                Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING,
                                        ComponentSerialization.CODEC).fieldOf("translations")
                                        .codec())
                                        .fieldOf("languages")
                                        .forGetter(TranslationComponent::getTranslations))
                                .apply(instance, TranslationComponent::new));
    }

    public Map<String, Map<String, Component>> getTranslations() {
        return translations;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, TranslationComponent> streamCodec() {
        return ByteBufCodecs
                .<RegistryFriendlyByteBuf, String, Map<String, Component>, Map<String, Map<String, Component>>>map(
                        HashMap::new,
                        ByteBufCodecs.STRING_UTF8.cast(),
                        ByteBufCodecs.<RegistryFriendlyByteBuf, String, Component, Map<String, Component>>map(
                                HashMap::new,
                                ByteBufCodecs.STRING_UTF8.cast(),
                                ComponentSerialization.STREAM_CODEC))
                .map(TranslationComponent::new, TranslationComponent::getTranslations);
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "translation_component");
    }
}
