package net.zic.ascension.impl.core.system;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.impl.core.component.*;

import java.util.Map;
import java.util.Optional;
import java.util.Collection;
import java.util.List;
import java.util.ArrayList;

/**
 * The system which handles translation things
 */
public final class TranslationSystem {
    public void registerTranslations(LanguageProvider provider, String lang) {
        EcsRegistries.ECS_ENTITY_REGISTRY.listElements().forEach(source -> {
            Optional<TranslationComponent> component = source.value().getComponent(TranslationComponent.class);

            if (component.isPresent()) {
                Map<String, Component> translations = component.get().getTranslations().get(lang);

                if (!(translations == null)) {
                    translations.entrySet().forEach(translation -> {
                        provider.add(translation.getKey(), translation.getValue());
                    });
                }
            }
        });
    }

    public static Collection<String> getLanguages() {
        var entities = EcsRegistries.ECS_ENTITY_REGISTRY.listElements();
        List<String> languages = new ArrayList<>();

        entities.forEach(entity -> {
            var translationComponent = entity.value().getComponent(TranslationComponent.class);
            if (translationComponent.isPresent()) {
                translationComponent.get().getTranslations().keySet().forEach(lang -> {
                    if (!languages.contains(lang)) {
                        languages.add(lang);
                    }
                });
            }
        });

        return languages;
    }
}
