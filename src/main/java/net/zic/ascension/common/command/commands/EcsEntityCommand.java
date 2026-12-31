package net.zic.ascension.common.command.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.EntityHitResult;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.common.command.CommandInspectionTarget;
import java.util.stream.Collectors;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ArrayList;
import java.util.Set;

public final class EcsEntityCommand {

    private static final SuggestionProvider<CommandSourceStack> REGISTERED_ECS_ENTITIES = (ctx,
            builder) -> SharedSuggestionProvider.suggestResource(EcsRegistries.ECS_ENTITY_REGISTRY.keySet(), builder);

    private static final SuggestionProvider<CommandSourceStack> HELD_ECS_ENTITIES = (ctx, builder) -> {
        try {
            Collection<? extends Entity> targets = EntityArgument.getEntities(ctx, "targets");
            Set<Identifier> suggestions = new LinkedHashSet<>();
            for (Entity entity : targets) {
                if (entity instanceof LivingEntity living) {
                    OriginSource source = AscensionOriginSourceHelper.getEntitySource(living);
                    if (source != null) {
                        suggestions.addAll(AscensionOriginSourceHelper.getEcsEntityIds(source));
                    }
                }
            }
            return SharedSuggestionProvider.suggestResource(suggestions, builder);
        } catch (Exception ignored) {
            return builder.buildFuture();
        }
    };

    private EcsEntityCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("ecs_entity")
                .then(Commands.literal("grant")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("id", IdentifierArgument.id())
                                        .suggests(REGISTERED_ECS_ENTITIES)
                                        .executes(ctx -> grant(
                                                ctx,
                                                EntityArgument.getEntities(ctx, "targets"),
                                                IdentifierArgument.getId(ctx, "id"))))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("id", IdentifierArgument.id())
                                        .suggests(HELD_ECS_ENTITIES)
                                        .executes(ctx -> remove(
                                                ctx,
                                                EntityArgument.getEntities(ctx, "targets"),
                                                IdentifierArgument.getId(ctx, "id"))))))
                .then(Commands.literal("evolve")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("id", IdentifierArgument.id())
                                        .suggests(HELD_ECS_ENTITIES)
                                        .executes(ctx -> evolve(
                                                ctx,
                                                EntityArgument.getEntities(ctx, "targets"),
                                                IdentifierArgument.getId(ctx, "id"))))))
                .then(Commands.literal("devolve")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("id", IdentifierArgument.id())
                                        .suggests(HELD_ECS_ENTITIES)
                                        .executes(ctx -> devolve(
                                                ctx,
                                                EntityArgument.getEntities(ctx, "targets"),
                                                IdentifierArgument.getId(ctx, "id"))))))
                .then(Commands.literal("verify")
                        .executes(ctx -> verifyEntity(ctx.getSource(), ctx.getSource().getEntityOrException()))
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(
                                        ctx -> verifyEntity(ctx.getSource(), EntityArgument.getEntity(ctx, "target")))))

                .then(Commands.literal("list")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> list(
                                        ctx,
                                        EntityArgument.getEntity(ctx, "target")))));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> buildAs(String name) {
        return Commands.literal(name)
                .executes(ctx -> inspectLookOrSelf(ctx))
                .then(Commands.argument("target", EntityArgument.entity())
                        .executes(ctx -> inspect(ctx, EntityArgument.getEntity(ctx, "target"))));
    }

    private static int inspectLookOrSelf(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.literal("Specify a target entity when running from console."));
            return 0;
        }

        EntityHitResult hit = CommandInspectionTarget.find(
                player, 16.0D, entity -> entity instanceof LivingEntity);
        LivingEntity target = hit != null && hit.getEntity() instanceof LivingEntity living
                ? living
                : player;

        return inspect(ctx, target);
    }

    private static int inspect(CommandContext<CommandSourceStack> ctx, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            ctx.getSource().sendFailure(Component.literal("Target must be a living entity."));
            return 0;
        }

        OriginSource source = AscensionOriginSourceHelper.getEntitySource(living);
        if (source == null) {
            ctx.getSource().sendFailure(Component.literal("Target has no Ascension source."));
            return 0;
        }

        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        Collection<EcsEntityInstance> instances = AscensionOriginSourceHelper.getEcsEntities(source);

        ctx.getSource().sendSuccess(() -> Component.literal(
                "=== ECS Entities for " + living.getName().getString() + " (" + instances.size() + ") ===")
                .withStyle(ChatFormatting.GOLD), false);

        if (instances.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("  (none)")
                    .withStyle(ChatFormatting.GRAY), false);
        } else {
            for (EcsEntityInstance instance : instances) {
                Integer invIdx = AscensionOriginSourceHelper.getInvarientIndex(source, instance);
                String components = instance.getComponentHolder().getComponentInstances().stream()
                        .map(EcsComponentInstance::getComponent)
                        .map(comp -> comp.identifier().toString())
                        .collect(Collectors.joining(", "));

                ctx.getSource().sendSuccess(() -> Component.literal("  • ")
                        .withStyle(ChatFormatting.DARK_GRAY)
                        .append(Component.literal(instance.getEcsEntityId().toString())
                                .withStyle(ChatFormatting.AQUA))
                        .append(Component.literal(" [idx=" + (invIdx != null ? invIdx : "?") + "]")
                                .withStyle(ChatFormatting.DARK_GRAY))
                        .append(Component.literal("\n    components: ")
                                .withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(components.isEmpty() ? "(none)" : components)
                                .withStyle(ChatFormatting.WHITE)),
                        false);
            }
        }

        if (holder != null && !holder.getEvolutionHistory().isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("  Evolution History:")
                    .withStyle(ChatFormatting.YELLOW), false);
            for (EcsEntityHolder.EvolutionRecord record : holder.getEvolutionHistory()) {
                String consumed = record.consumedIds().stream()
                        .map(Identifier::toString)
                        .collect(Collectors.joining(" + "));
                ctx.getSource().sendSuccess(() -> Component.literal("    " + consumed + " -> " + record.targetId())
                        .withStyle(ChatFormatting.GREEN), false);
            }
        }

        return 1;
    }

    private static int grant(
            CommandContext<CommandSourceStack> ctx,
            Collection<? extends Entity> targets,
            Identifier id) {
        int livingCount = 0;
        int affected = 0;
        for (Entity entity : targets) {
            if (entity instanceof LivingEntity living) {
                livingCount++;
                OriginSource source = AscensionOriginSourceHelper.getEntitySource(living);
                if (source != null && AscensionOriginSourceHelper.addEcsEntity(source, id)) {
                    affected++;
                }
            }
        }

        if (livingCount == 0) {
            ctx.getSource().sendFailure(Component.literal("No living entities matched target selector."));
            return 0;
        }

        final int count = affected;
        if (count == 0) {
            ctx.getSource().sendFailure(Component.literal(
                    "Could not grant '" + id + "' (already held, archived from evolution, unknown ID, or canceled)."));
            return 0;
        }

        ctx.getSource().sendSuccess(() -> Component.literal(
                "Granted ECS entity '" + id + "' to " + count + " target(s)."), true);
        return count;
    }

    private static int remove(
            CommandContext<CommandSourceStack> ctx,
            Collection<? extends Entity> targets,
            Identifier id) {
        int livingCount = 0;
        int affected = 0;
        for (Entity entity : targets) {
            if (entity instanceof LivingEntity living) {
                livingCount++;
                OriginSource source = AscensionOriginSourceHelper.getEntitySource(living);
                if (source != null && AscensionOriginSourceHelper.removeEcsEntityFinal(source, id)) {
                    affected++;
                }
            }
        }

        if (livingCount == 0) {
            ctx.getSource().sendFailure(Component.literal("No living entities matched target selector."));
            return 0;
        }

        final int count = affected;
        if (count == 0) {
            ctx.getSource().sendFailure(Component.literal(
                    "Could not remove '" + id + "' (not held or canceled)."));
            return 0;
        }

        ctx.getSource().sendSuccess(() -> Component.literal(
                "Removed ECS entity '" + id + "' from " + count + " target(s)."), true);
        return count;
    }

    private static int evolve(
            CommandContext<CommandSourceStack> ctx,
            Collection<? extends Entity> targets,
            Identifier id) {
        int livingCount = 0;
        int affected = 0;
        for (Entity entity : targets) {
            if (entity instanceof LivingEntity living) {
                livingCount++;
                OriginSource source = AscensionOriginSourceHelper.getEntitySource(living);
                if (source != null && AscensionOriginSourceHelper.triggerManualEvolution(source, id)) {
                    affected++;
                }
            }
        }

        if (livingCount == 0) {
            ctx.getSource().sendFailure(Component.literal("No living entities matched target selector."));
            return 0;
        }

        final int count = affected;
        if (count == 0) {
            ctx.getSource().sendFailure(Component.literal(
                    "Could not evolve '" + id + "' (requirements unmet, not held, or canceled)."));
            return 0;
        }

        ctx.getSource().sendSuccess(() -> Component.literal(
                "Triggered evolution on '" + id + "' for " + count + " target(s)."), true);
        return count;
    }

    private static int devolve(
            CommandContext<CommandSourceStack> ctx,
            Collection<? extends Entity> targets,
            Identifier id) {
        int livingCount = 0;
        int affected = 0;
        for (Entity entity : targets) {
            if (entity instanceof LivingEntity living) {
                livingCount++;
                OriginSource source = AscensionOriginSourceHelper.getEntitySource(living);
                if (source != null && AscensionOriginSourceHelper.devolveEcsEntity(source, id)) {
                    affected++;
                }
            }
        }

        if (livingCount == 0) {
            ctx.getSource().sendFailure(Component.literal("No living entities matched target selector."));
            return 0;
        }

        final int count = affected;
        if (count == 0) {
            ctx.getSource().sendFailure(Component.literal(
                    "Could not devolve '" + id + "' (no evolution history or canceled)."));
            return 0;
        }

        ctx.getSource().sendSuccess(() -> Component.literal(
                "Devolved '" + id + "' for " + count + " target(s)."), true);
        return count;
    }

    private static int list(CommandContext<CommandSourceStack> ctx, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            ctx.getSource().sendFailure(Component.literal("Target must be a living entity."));
            return 0;
        }

        OriginSource source = AscensionOriginSourceHelper.getEntitySource(living);
        if (source == null) {
            ctx.getSource().sendFailure(Component.literal("Target has no Ascension source."));
            return 0;
        }

        List<String> ids = AscensionOriginSourceHelper.getEcsEntityIds(source).stream()
                .map(Identifier::toString)
                .toList();

        if (ids.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                    living.getName().getString() + " has no active ECS entities."), false);
            return 1;
        }

        ctx.getSource().sendSuccess(() -> Component.literal(
                living.getName().getString() + " active ECS entities (" + ids.size() + "): "
                        + String.join(", ", ids)),
                false);
        return 1;
    }

    private static int verifyEntity(CommandSourceStack sourceStack, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            sourceStack.sendFailure(Component.literal("Target must be a LivingEntity."));
            return 0;
        }

        OriginSource source = AscensionOriginSourceHelper.getEntitySource(living);
        EcsEntityHolder holder = source != null
                ? source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get())
                : null;
        if (holder == null) {
            sourceStack.sendFailure(Component.literal("Target has no EcsEntityHolder."));
            return 0;
        }
        List<String> errors = holder.verifyInvariants();

        if (errors.isEmpty()) {
            sourceStack.sendSuccess(
                    () -> Component.literal("ECS Holder verified clean for " + target.getName().getString()
                            + " (" + holder.getEcsEntities().size() + " active, "
                            + holder.getEvolutionHistory().size() + " evolutions)."),
                    false);
            return 1;
        }

        sourceStack.sendFailure(Component.literal("ECS Holder invariant check failed (" + errors.size() + " issues):"));
        for (String err : errors) {
            sourceStack.sendFailure(Component.literal(" - " + err));
        }
        return 0;
    }
}
