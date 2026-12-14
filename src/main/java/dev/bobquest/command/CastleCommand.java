package dev.bobquest.command;

import java.util.Arrays;
import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import dev.bobquest.Bobquest;
import dev.bobquest.artifact.Artifact;
import dev.bobquest.artifact.ArtifactHunt;
import dev.bobquest.castle.Castle;
import dev.bobquest.castle.CastleBuilds;
import dev.bobquest.castle.CastleService;
import dev.bobquest.castle.CastleWing;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Operators only, for old worlds and for testing:
 * /bobquest castle                          where the castle is and how far each wing has come
 * /bobquest castle place [here]             build one near spawn, or with its gate in front of you
 * /bobquest castle advance [wing]           finish the wing's current stage (by default the first wing that isn't restored)
 * /bobquest castle stage [wing] [stage]     put a wing at a stage (0 is the ruin)
 * /bobquest castle map [player]             hand out another copy of the map
 * /bobquest castle tp                       go to its courtyard
 * /bobquest castle artifact <id> [remove]  put an artifact on its pedestal, or take it off again
 * /bobquest castle artifact <id> next      hide it in the next place of its kind the group searches
 * /bobquest castle forget                   stop treating it as the castle (the blocks stay), so another can be placed
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class CastleCommand {
    private static final SimpleCommandExceptionType NO_CASTLE = error("none");
    private static final SimpleCommandExceptionType HAS_CASTLE = error("exists");
    private static final SimpleCommandExceptionType NO_SITE = error("no_site");
    private static final SimpleCommandExceptionType NOT_OVERWORLD = error("not_overworld");
    private static final DynamicCommandExceptionType NOT_OPEN = new DynamicCommandExceptionType(
            wing -> Component.translatable("bobquest.command.castle.not_open", wing));
    private static final DynamicCommandExceptionType DONE = new DynamicCommandExceptionType(
            wing -> Component.translatable("bobquest.command.castle.done", wing));

    private static final DynamicCommandExceptionType ALREADY_HOME = new DynamicCommandExceptionType(
            artifact -> Component.translatable("bobquest.command.castle.artifact_already_home", artifact));
    private static final DynamicCommandExceptionType NO_ARTIFACT = new DynamicCommandExceptionType(
            artifact -> Component.translatable("bobquest.command.castle.no_artifact", artifact));

    private CastleCommand() {
    }

    private static SimpleCommandExceptionType error(String key) {
        return new SimpleCommandExceptionType(Component.translatable("bobquest.command.castle." + key));
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bobquest")
                .then(Commands.literal("castle")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> info(ctx.getSource()))
                        .then(Commands.literal("place")
                                .executes(ctx -> place(ctx.getSource(), false))
                                .then(Commands.literal("here").executes(ctx -> place(ctx.getSource(), true))))
                        .then(Commands.literal("advance")
                                .executes(ctx -> advance(ctx.getSource(), next(ctx.getSource())))
                                .then(wingArgument().executes(ctx -> advance(ctx.getSource(), wing(ctx)))))
                        .then(Commands.literal("stage")
                                .then(wingArgument()
                                        .then(Commands.argument("stage", IntegerArgumentType.integer(0, 10))
                                                .executes(ctx -> stage(ctx.getSource(), wing(ctx), IntegerArgumentType.getInteger(ctx, "stage"))))))
                        .then(Commands.literal("map")
                                .executes(ctx -> map(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.players())
                                        .executes(BobquestCommand.forEach((ctx, player) -> map(ctx.getSource(), player)))))
                        .then(Commands.literal("tp")
                                .executes(ctx -> tp(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.players())
                                        .executes(BobquestCommand.forEach((ctx, player) -> tp(ctx.getSource(), player)))))
                        .then(Commands.literal("artifact")
                                .then(Commands.argument("artifact", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(Artifact.values()).map(Artifact::id), builder))
                                        .executes(ctx -> artifact(ctx, true))
                                        .then(Commands.literal("remove").executes(ctx -> artifact(ctx, false)))
                                        .then(Commands.literal("next").executes(CastleCommand::artifactNext))))
                        .then(Commands.literal("forget").executes(ctx -> forget(ctx.getSource())))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> wingArgument() {
        return Commands.argument("wing", StringArgumentType.word())
                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                        Arrays.stream(CastleWing.values()).filter(CastleWing::open).map(CastleWing::id), builder));
    }

    /** The wing named in the command, if it can be restored. */
    private static CastleWing wing(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "wing");
        CastleWing wing = CastleWing.byId(id);
        if (wing == null || !wing.open()) {
            throw NOT_OPEN.create(id);
        }
        return wing;
    }

    private static Castle castle(CommandSourceStack source) throws CommandSyntaxException {
        Castle castle = Castle.get(source.getServer());
        if (!castle.exists()) {
            throw NO_CASTLE.create();
        }
        return castle;
    }

    private static int info(CommandSourceStack source) throws CommandSyntaxException {
        Castle castle = castle(source);
        BlockPos gate = castle.world(CastleBuilds.GATE);
        source.sendSuccess(() -> Component.translatable(castle.found() ? "bobquest.command.castle.info" : "bobquest.command.castle.info_unfound",
                gate.getX(), gate.getY(), gate.getZ(), castle.foundBy()).withStyle(ChatFormatting.GOLD), false);
        for (CastleWing wing : CastleWing.values()) {
            if (wing.open()) {
                source.sendSuccess(() -> progress(castle, wing), false);
            }
        }
        return 1;
    }

    private static Component progress(Castle castle, CastleWing wing) {
        return Component.translatable("bobquest.command.castle.wing", wing.displayName(), castle.stage(wing), wing.stages().size());
    }

    private static int place(CommandSourceStack source, boolean here) throws CommandSyntaxException {
        if (Castle.get(source.getServer()).exists()) {
            throw HAS_CASTLE.create();
        }
        ServerLevel level = source.getServer().overworld();
        if (here) {
            if (source.getLevel().dimension() != Level.OVERWORLD) {
                throw NOT_OVERWORLD.create();
            }
            Direction facing = Direction.fromYRot(source.getRotation().y);
            CastleService.build(level, BlockPos.containing(source.getPosition()).relative(facing, 3), facing.getOpposite());
        } else if (!CastleService.buildNearSpawn(level, level.getRandom())) {
            throw NO_SITE.create();
        }
        source.getServer().getPlayerList().getPlayers().forEach(CastleService::giveMap);
        BlockPos gate = Castle.get(source.getServer()).world(CastleBuilds.GATE);
        source.sendSuccess(() -> Component.translatable("bobquest.command.castle.placed", gate.getX(), gate.getY(), gate.getZ()), true);
        return 1;
    }

    private static CastleWing next(CommandSourceStack source) throws CommandSyntaxException {
        Castle castle = castle(source);
        return Arrays.stream(CastleWing.values()).filter(w -> !castle.restored(w)).findFirst().orElse(CastleWing.TREASURY);
    }

    private static int advance(CommandSourceStack source, CastleWing wing) throws CommandSyntaxException {
        Castle castle = castle(source);
        if (!CastleService.finishStage(source.getServer(), wing)) {
            throw DONE.create(wing.displayName());
        }
        source.sendSuccess(() -> progress(castle, wing), true);
        return castle.stage(wing);
    }

    private static int stage(CommandSourceStack source, CastleWing wing, int stage) throws CommandSyntaxException {
        Castle castle = castle(source);
        CastleService.setStage(source.getServer(), wing, stage);
        source.sendSuccess(() -> progress(castle, wing), true);
        return castle.stage(wing);
    }

    private static int map(CommandSourceStack source, ServerPlayer player) throws CommandSyntaxException {
        Castle castle = castle(source);
        ItemHandlerHelper.giveItemToPlayer(player, CastleService.map(source.getServer().overworld(), castle));
        source.sendSuccess(() -> Component.translatable("bobquest.command.castle.map", player.getDisplayName()), true);
        return 1;
    }

    private static int tp(CommandSourceStack source, ServerPlayer player) throws CommandSyntaxException {
        BlockPos to = castle(source).world(CastleBuilds.COURTYARD);
        player.teleportTo(source.getServer().overworld(), to.getX() + 0.5, to.getY(), to.getZ() + 0.5, player.getYRot(), 0);
        return 1;
    }

    private static Artifact artifact(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "artifact");
        Artifact artifact = Artifact.byId(id);
        if (artifact == null) {
            throw NO_ARTIFACT.create(id);
        }
        return artifact;
    }

    private static int artifactNext(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        Castle castle = castle(source);
        Artifact artifact = artifact(ctx);
        if (castle.has(artifact)) {
            throw ALREADY_HOME.create(artifact.displayName());
        }
        ArtifactHunt.get(source.getServer()).makeSure(artifact);
        source.sendSuccess(() -> Component.translatable("bobquest.command.castle.artifact_next", artifact.displayName()), true);
        return 1;
    }

    private static int artifact(CommandContext<CommandSourceStack> ctx, boolean there) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        castle(source);
        Artifact artifact = artifact(ctx);
        CastleService.setArtifact(source.getServer(), artifact, there ? source.getTextName() : null, List.of());
        source.sendSuccess(() -> Component.translatable(there ? "bobquest.command.castle.artifact" : "bobquest.command.castle.artifact_removed",
                artifact.displayName()), true);
        return 1;
    }

    private static int forget(CommandSourceStack source) throws CommandSyntaxException {
        castle(source);
        CastleService.forget(source.getServer());
        source.sendSuccess(() -> Component.translatable("bobquest.command.castle.forgotten"), true);
        return 1;
    }
}
