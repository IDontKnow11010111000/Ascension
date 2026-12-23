package net.zic.ascension.impl.core.component.item;

import net.zic.ascension.impl.core.component.BaseComponent;

/**
 * The Tooltip component which just holds a type of item tooltip
 */
public class FoodComponent extends BaseComponent {
    private final int nutrition;
    private final float saturationModifier;
    private final boolean alwaysEdible;

    public FoodComponent(
            int nutrition,
            float saturationModifier,
            boolean alwaysEdible) {
        this.nutrition = nutrition;
        this.saturationModifier = saturationModifier;
        this.alwaysEdible = alwaysEdible;
    }

    public int getNutrition() {
        return nutrition;
    }

    public float getSaturationModifier() {
        return saturationModifier;
    }

    public boolean getAlwaysEdible() {
        return alwaysEdible;
    }
}
