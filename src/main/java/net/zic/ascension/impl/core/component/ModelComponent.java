package net.zic.ascension.impl.core.component;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@RegisterEcsComponent
public class ModelComponent implements EcsComponent<ModelComponent.Data> {

    private static final SerializerHandler<Data> SERIALIZER_HANDLER = new DataSerializerHandler();
    private static final SyncHandler<Data> SYNC_HANDLER = new SyncHandler.UnitSyncHandler<>();

    public enum ModelKind {
        FLAT("flat"),
        CUSTOM("custom"),
        BLOCK("block"),
        GECKOLIB("geckolib"),
        ENTITY("entity");

        private final String serializedName;

        ModelKind(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return serializedName;
        }

        public static final Codec<ModelKind> CODEC = Codec.STRING
                .comapFlatMap(raw -> switch (raw.trim().toLowerCase(Locale.ROOT)) {
                    case "flat", "item" -> DataResult.success(FLAT);
                    case "custom" -> DataResult.success(CUSTOM);
                    case "block" -> DataResult.success(BLOCK);
                    case "geckolib", "geo" -> DataResult.success(GECKOLIB);
                    case "entity", "mob" -> DataResult.success(ENTITY);
                    default -> DataResult.error(() -> "Unknown ModelComponent kind: '" + raw + "'");
                }, ModelKind::serializedName);
    }

    public enum BlockShape {
        CUBE("cube"),
        TINTED_CUBE("tinted_cube"),
        CROSS("cross"),
        TINTED_CROSS("tinted_cross"),
        CUBE_BOTTOM_TOP("cube_bottom_top"),
        CUBE_COLUMN("cube_column"),
        PILLAR("pillar"),
        HORIZONTAL_FACING("horizontal_facing"),
        FACING("facing"),
        STAIRS("stairs"),
        SLAB("slab"),
        WALL("wall"),
        FENCE("fence"),
        FENCE_GATE("fence_gate"),
        DOOR("door"),
        TRAPDOOR("trapdoor"),
        BUTTON("button"),
        PRESSURE_PLATE("pressure_plate"),
        CROP("crop"),
        TINTED_CROP("tinted_crop"),
        LIT_TOGGLE("lit_toggle"),
        MULTIPART_CONNECTIONS("multipart_connections"),
        PARTICLE_ONLY("particle_only");

        private final String serializedName;

        BlockShape(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return serializedName;
        }

        public static final Codec<BlockShape> CODEC = Codec.STRING
                .comapFlatMap(raw -> switch (raw.trim().toLowerCase(Locale.ROOT)) {
                    case "cube", "cube_all" -> DataResult.success(CUBE);
                    case "tinted_cube" -> DataResult.success(TINTED_CUBE);
                    case "cross", "plant" -> DataResult.success(CROSS);
                    case "tinted_cross", "tinted_plant" -> DataResult.success(TINTED_CROSS);
                    case "cube_bottom_top" -> DataResult.success(CUBE_BOTTOM_TOP);
                    case "cube_column", "column" -> DataResult.success(CUBE_COLUMN);
                    case "pillar", "axis", "log" -> DataResult.success(PILLAR);
                    case "horizontal_facing", "orientable" -> DataResult.success(HORIZONTAL_FACING);
                    case "facing", "directional" -> DataResult.success(FACING);
                    case "stairs" -> DataResult.success(STAIRS);
                    case "slab" -> DataResult.success(SLAB);
                    case "wall" -> DataResult.success(WALL);
                    case "fence" -> DataResult.success(FENCE);
                    case "fence_gate" -> DataResult.success(FENCE_GATE);
                    case "door" -> DataResult.success(DOOR);
                    case "trapdoor" -> DataResult.success(TRAPDOOR);
                    case "button" -> DataResult.success(BUTTON);
                    case "pressure_plate" -> DataResult.success(PRESSURE_PLATE);
                    case "crop", "stage", "stages" -> DataResult.success(CROP);
                    case "tinted_crop", "tinted_stage", "tinted_stages" -> DataResult.success(TINTED_CROP);
                    case "lit_toggle", "toggle", "boolean" -> DataResult.success(LIT_TOGGLE);
                    case "multipart_connections", "multipart" -> DataResult.success(MULTIPART_CONNECTIONS);
                    case "particle_only", "invisible" -> DataResult.success(PARTICLE_ONLY);
                    default -> DataResult.error(() -> "Unknown ModelComponent block_shape: '" + raw + "'");
                }, BlockShape::serializedName);
    }

    public enum EntityRenderMode {
        GECKOLIB("geckolib"),
        JAVA_LAYER("java_layer"),
        ITEM_DISPLAY("item_display"),
        INVISIBLE("invisible");

        private final String serializedName;

        EntityRenderMode(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return serializedName;
        }

        public static final Codec<EntityRenderMode> CODEC = Codec.STRING
                .comapFlatMap(raw -> switch (raw.trim().toLowerCase(Locale.ROOT)) {
                    case "geckolib", "geo" -> DataResult.success(GECKOLIB);
                    case "java_layer", "layer", "vanilla" -> DataResult.success(JAVA_LAYER);
                    case "item_display", "item", "flying_item" -> DataResult.success(ITEM_DISPLAY);
                    case "invisible", "none" -> DataResult.success(INVISIBLE);
                    default -> DataResult.error(() -> "Unknown ModelComponent entity_mode: '" + raw + "'");
                }, EntityRenderMode::serializedName);
    }

    private final Optional<ModelKind> kind;
    private final Optional<Identifier> customModel;
    private final Optional<List<Identifier>> layers;
    private final Map<String, Identifier> textures;
    private final boolean handheld;
    private final Optional<List<JsonElement>> tints;
    private final BlockShape blockShape;
    private final Optional<Identifier> baseTextureBlock;
    private final Optional<String> stateProperty;
    private final int maxStage;
    private final Optional<List<JsonElement>> blockTints;
    private final EntityRenderMode entityMode;
    private final Optional<Identifier> geoModel;
    private final Optional<Identifier> geoAnimation;
    private final Optional<Identifier> entityTexture;
    private final Optional<List<Identifier>> entityOverlayTextures;
    private final Optional<Identifier> modelLayer;
    private final String modelLayerPart;
    private final float renderScale;
    private final float shadowRadius;

    public ModelComponent() {
        this(
                Optional.empty(), Optional.empty(), Optional.empty(), Map.of(),
                false, Optional.empty(),
                BlockShape.CUBE, Optional.empty(), Optional.empty(), 7, Optional.empty(),
                EntityRenderMode.GECKOLIB, Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), "main", 1.0f, 0.5f);
    }

    public ModelComponent(
            Optional<ModelKind> kind,
            Optional<Identifier> customModel,
            Optional<List<Identifier>> layers,
            Map<String, Identifier> textures,
            boolean handheld,
            Optional<List<JsonElement>> tints,
            BlockShape blockShape,
            Optional<Identifier> baseTextureBlock,
            Optional<String> stateProperty,
            int maxStage,
            Optional<List<JsonElement>> blockTints,
            EntityRenderMode entityMode,
            Optional<Identifier> geoModel,
            Optional<Identifier> geoAnimation,
            Optional<Identifier> entityTexture,
            Optional<List<Identifier>> entityOverlayTextures,
            Optional<Identifier> modelLayer,
            String modelLayerPart,
            float renderScale,
            float shadowRadius) {
        this.kind = kind;
        this.customModel = customModel;
        this.layers = layers.map(List::copyOf);
        this.textures = Map.copyOf(textures);
        this.handheld = handheld;
        this.tints = tints.map(List::copyOf);
        this.blockShape = blockShape;
        this.baseTextureBlock = baseTextureBlock;
        this.stateProperty = stateProperty;
        this.maxStage = maxStage;
        this.blockTints = blockTints.map(List::copyOf);
        this.entityMode = entityMode;
        this.geoModel = geoModel;
        this.geoAnimation = geoAnimation;
        this.entityTexture = entityTexture;
        this.entityOverlayTextures = entityOverlayTextures.map(List::copyOf);
        this.modelLayer = modelLayer;
        this.modelLayerPart = modelLayerPart;
        this.renderScale = renderScale;
        this.shadowRadius = shadowRadius;
    }

    public Optional<ModelKind> getExplicitKind() {
        return kind;
    }

    public ModelKind getKind() {
        if (kind.isPresent())
            return kind.get();
        if (geoModel.isPresent() || geoAnimation.isPresent())
            return ModelKind.GECKOLIB;
        if (modelLayer.isPresent() || entityTexture.isPresent())
            return ModelKind.ENTITY;
        if (customModel.isPresent())
            return ModelKind.CUSTOM;
        return ModelKind.FLAT;
    }

    public Optional<Identifier> getCustomModel() {
        return customModel;
    }

    public Optional<List<Identifier>> getLayers() {
        return layers;
    }

    public Map<String, Identifier> getTextures() {
        return textures;
    }

    public boolean isHandheld() {
        return handheld;
    }

    public Optional<List<JsonElement>> getRawTints() {
        return tints;
    }

    public BlockShape getBlockShape() {
        return blockShape;
    }

    public Optional<Identifier> getBaseTextureBlock() {
        return baseTextureBlock;
    }

    public Optional<String> getStateProperty() {
        return stateProperty;
    }

    public int getMaxStage() {
        return maxStage;
    }

    public Optional<List<JsonElement>> getRawBlockTints() {
        return blockTints;
    }

    public EntityRenderMode getEntityMode() {
        return entityMode;
    }

    public Optional<Identifier> getGeoModel() {
        return geoModel;
    }

    public Optional<Identifier> getGeoAnimation() {
        return geoAnimation;
    }

    public Optional<Identifier> getEntityTexture() {
        return entityTexture;
    }

    public Optional<List<Identifier>> getEntityOverlayTextures() {
        return entityOverlayTextures;
    }

    public Optional<Identifier> getModelLayer() {
        return modelLayer;
    }

    public String getModelLayerPart() {
        return modelLayerPart;
    }

    public float getRenderScale() {
        return renderScale;
    }

    public float getShadowRadius() {
        return shadowRadius;
    }

    @Override
    public Data newData(RegistryAccess access) {
        return new Data();
    }

    @Override
    public SerializerHandler<Data> serializerHandler() {
        return SERIALIZER_HANDLER;
    }

    @Override
    public SyncHandler<Data> syncHandler() {
        return SYNC_HANDLER;
    }

    // ──Data────────────────────────────────────────────────────────────────────

    public static final class Data implements EcsComponentData {
    }

    private static final class DataSerializerHandler implements SerializerHandler<Data> {
        @Override
        public Data read(ValueInput input, RegistryAccess access) {
            return new Data();
        }

        @Override
        public void write(Data writable, ValueOutput output, RegistryAccess access) {
        }
    }

    // ──Codec & Identifier──────────────────────────────────────────────────────

    @Override
    public MapCodec<? extends EcsComponent<Data>> codec() {
        return getCodec();
    }

    private record ItemGroup(
            Optional<Identifier> customModel,
            Optional<List<Identifier>> layers,
            Map<String, Identifier> textures,
            boolean handheld,
            Optional<List<JsonElement>> tints) {
        static final MapCodec<ItemGroup> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.optionalFieldOf("model").forGetter(ItemGroup::customModel),
                Identifier.CODEC.listOf().optionalFieldOf("layers").forGetter(ItemGroup::layers),
                Codec.unboundedMap(Codec.STRING, Identifier.CODEC).optionalFieldOf("textures", Map.of())
                        .forGetter(ItemGroup::textures),
                Codec.BOOL.optionalFieldOf("handheld", false).forGetter(ItemGroup::handheld),
                ExtraCodecs.JSON.listOf().optionalFieldOf("tints").forGetter(ItemGroup::tints))
                .apply(i, ItemGroup::new));
    }

    private record BlockGroup(
            BlockShape blockShape,
            Optional<Identifier> baseTextureBlock,
            Optional<String> stateProperty,
            int maxStage,
            Optional<List<JsonElement>> blockTints) {
        static final MapCodec<BlockGroup> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BlockShape.CODEC.optionalFieldOf("block_shape", BlockShape.CUBE).forGetter(BlockGroup::blockShape),
                Identifier.CODEC.optionalFieldOf("base_block").forGetter(BlockGroup::baseTextureBlock),
                Codec.STRING.optionalFieldOf("property").forGetter(BlockGroup::stateProperty),
                Codec.INT.optionalFieldOf("max_stage", 7).forGetter(BlockGroup::maxStage),
                ExtraCodecs.JSON.listOf().optionalFieldOf("block_tints").forGetter(BlockGroup::blockTints))
                .apply(i, BlockGroup::new));
    }

    private record EntityGroup(
            EntityRenderMode entityMode,
            Optional<Identifier> geoModel,
            Optional<Identifier> geoAnimation,
            Optional<Identifier> entityTexture,
            Optional<List<Identifier>> entityOverlayTextures,
            Optional<Identifier> modelLayer,
            String modelLayerPart,
            float renderScale,
            float shadowRadius) {
        static final MapCodec<EntityGroup> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                EntityRenderMode.CODEC.optionalFieldOf("entity_mode", EntityRenderMode.GECKOLIB)
                        .forGetter(EntityGroup::entityMode),
                Identifier.CODEC.optionalFieldOf("geo_model").forGetter(EntityGroup::geoModel),
                Identifier.CODEC.optionalFieldOf("geo_animation").forGetter(EntityGroup::geoAnimation),
                Identifier.CODEC.optionalFieldOf("entity_texture").forGetter(EntityGroup::entityTexture),
                Identifier.CODEC.listOf().optionalFieldOf("entity_overlays")
                        .forGetter(EntityGroup::entityOverlayTextures),
                Identifier.CODEC.optionalFieldOf("model_layer").forGetter(EntityGroup::modelLayer),
                Codec.STRING.optionalFieldOf("model_layer_part", "main").forGetter(EntityGroup::modelLayerPart),
                Codec.FLOAT.optionalFieldOf("scale", 1.0f).forGetter(EntityGroup::renderScale),
                Codec.FLOAT.optionalFieldOf("shadow_radius", 0.5f).forGetter(EntityGroup::shadowRadius))
                .apply(i, EntityGroup::new));
    }

    public static MapCodec<ModelComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                ModelKind.CODEC.optionalFieldOf("kind").forGetter(ModelComponent::getExplicitKind),
                ItemGroup.CODEC.forGetter(c -> new ItemGroup(c.customModel, c.layers, c.textures, c.handheld, c.tints)),
                BlockGroup.CODEC.forGetter(c -> new BlockGroup(c.blockShape, c.baseTextureBlock, c.stateProperty,
                        c.maxStage, c.blockTints)),
                EntityGroup.CODEC.forGetter(c -> new EntityGroup(
                        c.entityMode, c.geoModel, c.geoAnimation, c.entityTexture, c.entityOverlayTextures,
                        c.modelLayer, c.modelLayerPart, c.renderScale, c.shadowRadius)))
                .apply(instance, (kind, item, block, entity) -> new ModelComponent(
                        kind,
                        item.customModel(), item.layers(), item.textures(), item.handheld(), item.tints(),
                        block.blockShape(), block.baseTextureBlock(), block.stateProperty(), block.maxStage(),
                        block.blockTints(),
                        entity.entityMode(), entity.geoModel(), entity.geoAnimation(), entity.entityTexture(),
                        entity.entityOverlayTextures(),
                        entity.modelLayer(), entity.modelLayerPart(), entity.renderScale(), entity.shadowRadius())));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "base_model");
    }
}
