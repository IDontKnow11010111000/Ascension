package net.zic.ascension.datagen;

import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.zic.ascension.impl.core.system.TranslationSystem;
import net.zic.ascension.AscensionCraft;

public class AscEcsLangProvider extends LanguageProvider {
    private String lang;

    public AscEcsLangProvider(PackOutput output, String lang) {
        super(output, AscensionCraft.MOD_ID, lang);
        this.lang = lang;
    }

    @Override
    protected void addTranslations() {
        new TranslationSystem().registerTranslations(this, lang);
    }
}
