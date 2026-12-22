package net.zic.ascension.impl.core.component.cultivation;

import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.datapack.component.cultivation.CultivationLimitComponentType;
import net.zic.ascension.impl.core.component.BaseComponent;

import java.util.Optional;

/**
 * Optional limits on cultivation for an EcsEntity
 */
public class CultivationLimitComponent
        extends BaseComponent {
    private final Optional<Integer> maxMajorRealm;
    private final Optional<Integer> maxMinorRealm;

    public CultivationLimitComponent(Optional<Integer> maxMajorRealm, Optional<Integer> maxMinorRealm) {
        this.maxMajorRealm = maxMajorRealm;
        this.maxMinorRealm = maxMinorRealm;
    }

    public Optional<Integer> getMaxMajorRealm() {
        return maxMajorRealm;
    }

    public Optional<Integer> getMaxMinorRealm() {
        return maxMinorRealm;
    }

    @Override
    public EcsComponentType getType() {
        return new CultivationLimitComponentType();
    }
}
