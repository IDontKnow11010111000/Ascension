package net.zic.ascension.impl.core.component.legacy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.path.Path;
import net.zic.ascension.api.ascension.core.path.PathInstance;
import net.zic.ascension.api.ascension.core.path.realm.Realm;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.BaseComponent;
import net.zic.ascension.impl.core.path.simple.SimplePath;
import net.zic.ascension.impl.core.path.simple.SimplePathData;
import net.zic.ascension.impl.core.technique.RealmRefinementTechnique;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@RegisterEcsComponent
public class LegacyCultivationLimitComponent extends BaseComponent {

    public static final MapCodec<LegacyCultivationLimitComponent> CODEC = RecordCodecBuilder
            .mapCodec(instance -> instance.group(
                    Identifier.CODEC.listOf().optionalFieldOf("cultivation_paths", List.of())
                            .forGetter(LegacyCultivationLimitComponent::getCultivationPaths),
                    Codec.INT.optionalFieldOf("max_realm")
                            .forGetter(LegacyCultivationLimitComponent::getMaxRealm),
                    Codec.INT.optionalFieldOf("max_minor_realm")
                            .forGetter(LegacyCultivationLimitComponent::getMaxMinorRealm),
                    RealmRefinementTechnique.Refinement.CODEC.listOf().optionalFieldOf("refinements", List.of())
                            .forGetter(LegacyCultivationLimitComponent::getRefinements))
                    .apply(instance, LegacyCultivationLimitComponent::new));

    private final List<Identifier> cultivationPaths;
    private final Optional<Integer> maxRealm;
    private final Optional<Integer> maxMinorRealm;
    private final List<RealmRefinementTechnique.Refinement> refinements;

    public LegacyCultivationLimitComponent(
            List<Identifier> cultivationPaths,
            Optional<Integer> maxRealm,
            Optional<Integer> maxMinorRealm,
            List<RealmRefinementTechnique.Refinement> refinements) {
        this.cultivationPaths = cultivationPaths == null ? List.of() : List.copyOf(cultivationPaths);
        this.maxRealm = maxRealm == null ? Optional.empty() : maxRealm;
        this.maxMinorRealm = maxMinorRealm == null ? Optional.empty() : maxMinorRealm;
        this.refinements = refinements == null ? List.of() : List.copyOf(refinements);
    }

    public List<Identifier> getCultivationPaths() {
        return cultivationPaths;
    }

    public Optional<Integer> getMaxRealm() {
        return maxRealm;
    }

    public Optional<Integer> getMaxMinorRealm() {
        return maxMinorRealm;
    }

    public List<RealmRefinementTechnique.Refinement> getRefinements() {
        return refinements;
    }

    /**
     * Mirrors {@code SimpleTechnique#getCultivationLimit(PathInstance)} and
     * {@code RealmRefinementTechnique#getCultivationLimit(Identifier, Path)}.
     */
    public @Nullable Realm getCultivationLimit(PathInstance<?> path) {
        return getCultivationLimit(path.getPathId(), path.getPath());
    }

    public @Nullable Realm getCultivationLimit(Identifier pathId, Path<?> path) {
        if (maxRealm.isEmpty() || !cultivationPaths.contains(pathId)) {
            return null;
        }
        int major = maxRealm.get();
        if (major >= path.getMaxMajorRealm()) {
            return null;
        }
        int minor = Math.min(
                maxMinorRealm.orElseGet(() -> path.getMaxMinorRealm(major)),
                path.getMaxMinorRealm(major));
        Realm limit = Realm.of(major, minor);

        if (!refinements.isEmpty() && path instanceof SimplePath) {
            for (RealmRefinementTechnique.Refinement refinement : refinements) {
                if (refinement.realm() == limit.majorRealm()) {
                    return Realm.of(limit.majorRealm(), Math.max(limit.minorRealm(), refinement.minorLimit()));
                }
            }
        }
        return limit;
    }

    /**
     * Applies any realm refinements when this entity is added, realm changes, or
     * source finishes loading.
     */
    public void applyRefinements(OriginSource source, Identifier pathId) {
        if (refinements.isEmpty() || !cultivationPaths.contains(pathId)) {
            return;
        }
        PathInstance<?> instance = AscensionOriginSourceHelper.getPathInstance(source, pathId);
        if (instance == null) {
            return;
        }
        PathInstance<SimplePathData> simple = instance.as(SimplePath.class);
        if (simple == null) {
            return;
        }
        for (RealmRefinementTechnique.Refinement refinement : refinements) {
            if (instance.getCurrentMajorRealm() == refinement.realm()) {
                ((SimplePath) simple.getPath()).extendRefinement(simple, refinement.realm(), refinement.minorLimit());
            }
        }
    }

    /**
     * Mirrors {@code TechniqueCultivationLimits#canCultivate} for ECS entities
     * owning {@code skillId}
     * via {@code AddSkillsComponent}.
     */
    public static boolean canCultivate(OriginSource source, Identifier skillId, Identifier path,
            PathInstance<?> pathInstance) {
        if (source == null || skillId == null || pathInstance == null) {
            return true;
        }
        Set<Identifier> owners = AscensionOriginSourceHelper.getSkillOwners(source, skillId);
        if (owners.isEmpty()) {
            return true;
        }

        for (Identifier owner : owners) {
            var entityInstance = AscensionOriginSourceHelper.getEcsEntity(source, owner);
            if (entityInstance == null) {
                return true;
            }
            var compInst = entityInstance.getComponentHolder().getComponent(getIdentifier());
            if (compInst == null || !(compInst.getComponent() instanceof LegacyCultivationLimitComponent limitComp)) {
                return true;
            }
            if (!limitComp.getCultivationPaths().contains(path) || limitComp.getMaxRealm().isEmpty()) {
                return true;
            }
            Realm limit = limitComp.getCultivationLimit(pathInstance);
            if (limit == null
                    || pathInstance.getCurrentMajorRealm() < 0
                    || pathInstance.getCurrentRealm().compareTo(limit) < 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    public MapCodec<? extends EcsComponent<Data>> codec() {
        return CODEC;
    }

    public static MapCodec<LegacyCultivationLimitComponent> getCodec() {
        return CODEC;
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return AscensionCraft.prefix("legacy/cultivation_limit");
    }
}
