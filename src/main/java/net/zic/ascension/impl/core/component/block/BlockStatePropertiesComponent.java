package net.zic.ascension.impl.core.component.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.impl.core.component.BaseComponent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@RegisterEcsComponent
public class BlockStatePropertiesComponent extends BaseComponent {

    public static final class DynamicStringProperty extends Property<String> {
        private final List<String> values;

        public DynamicStringProperty(String name, List<String> values) {
            super(name, String.class);
            this.values = List.copyOf(values);
        }

        @Override
        public List<String> getPossibleValues() {
            return values;
        }

        @Override
        public String getName(String value) {
            return value;
        }

        @Override
        public Optional<String> getValue(String value) {
            String clean = value.trim().toLowerCase(Locale.ROOT);
            return values.contains(clean) ? Optional.of(clean) : Optional.empty();
        }

        @Override
        public int getInternalIndex(String value) {
            return values.indexOf(value);
        }
    }

    public record PropertyEntry(
            String name,
            String kind,
            int min,
            int max,
            List<String> values,
            Optional<String> defaultValue) {
        public static final Codec<PropertyEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(PropertyEntry::name),
                Codec.STRING.fieldOf("kind").forGetter(PropertyEntry::kind),
                Codec.INT.optionalFieldOf("min", 0).forGetter(PropertyEntry::min),
                Codec.INT.optionalFieldOf("max", 7).forGetter(PropertyEntry::max),
                Codec.STRING.listOf().optionalFieldOf("values", List.of()).forGetter(PropertyEntry::values),
                Codec.STRING.optionalFieldOf("default").forGetter(PropertyEntry::defaultValue))
                .apply(i, PropertyEntry::new));

        public Property<?> toVanillaProperty() {
            String cleanName = name.trim().toLowerCase(Locale.ROOT);
            return switch (kind.trim().toLowerCase(Locale.ROOT)) {
                case "bool", "boolean" -> BooleanProperty.create(cleanName);
                case "int", "integer" -> {
                    int safeMin = Math.max(0, Math.min(min, max));
                    int safeMax = Math.max(safeMin + 1, Math.max(min, max));
                    yield IntegerProperty.create(cleanName, safeMin, safeMax);
                }
                default -> {
                    List<String> enumVals = values.stream()
                            .map(v -> v.trim().toLowerCase(Locale.ROOT))
                            .filter(v -> !v.isEmpty())
                            .distinct()
                            .toList();
                    if (enumVals.size() < 2) {
                        enumVals = List.of("default", "alt");
                    }
                    yield new DynamicStringProperty(cleanName, enumVals);
                }
            };
        }
    }

    private final List<PropertyEntry> properties;

    public BlockStatePropertiesComponent(List<PropertyEntry> properties) {
        Set<String> seen = new HashSet<>();
        List<PropertyEntry> deduped = new ArrayList<>();
        for (PropertyEntry entry : properties) {
            String key = entry.name().trim().toLowerCase(Locale.ROOT);
            if (!key.isEmpty() && seen.add(key)) {
                deduped.add(entry);
            }
        }
        this.properties = List.copyOf(deduped);
    }

    public List<PropertyEntry> getProperties() {
        return properties;
    }

    @Override
    public MapCodec<BlockStatePropertiesComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BlockStatePropertiesComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                PropertyEntry.CODEC.listOf().fieldOf("properties")
                        .forGetter(BlockStatePropertiesComponent::getProperties))
                .apply(instance, BlockStatePropertiesComponent::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/state_properties");
    }
}
