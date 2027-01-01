package net.zic.ascension.impl.core.system;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.impl.core.component.*;
import net.zic.ascension.AscensionCraft;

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
        Map<String, String> seenKeys = new java.util.HashMap<>();

        EcsRegistries.ECS_ENTITY_REGISTRY.listElements().forEach(source -> {
            Optional<TranslationComponent> component = source.value().getComponent(TranslationComponent.class,
                    AscensionCraft.prefix("translation"));

            if (component.isPresent()) {
                Map<String, Component> translations = component.get().getTranslations().get(lang);

                if (translations != null) {
                    String entityId = source.key().identifier().toString();
                    translations.forEach((key, value) -> {
                        String previousEntity = seenKeys.putIfAbsent(key, entityId);
                        if (previousEntity != null) {
                            AscensionCraft.LOGGER.error(
                                    "Duplicate translation key '" + key + "' for lang '" + lang +
                                            "' found in both [" + previousEntity + "] and [" + entityId + "]");
                        } else {
                            provider.add(key, value);
                        }
                    });
                }
            }
        });
    }

    public static Collection<String> getLanguages() {
        var entities = EcsRegistries.ECS_ENTITY_REGISTRY.listElements();
        List<String> languages = new ArrayList<>();

        entities.forEach(entity -> {
            var translationComponent = entity.value().getComponent(TranslationComponent.class,
                    AscensionCraft.prefix("translation"));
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
