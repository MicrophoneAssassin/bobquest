package dev.bobquest.command;

import net.minecraft.core.BlockPos;
import dev.bobquest.discovery.Place;
import dev.bobquest.discovery.Discovery;
import java.util.List;
import java.util.Arrays;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;

import dev.bobquest.Bobquest;
import dev.bobquest.structure.gen.BuildingPlacer;
import dev.bobquest.structure.gen.BuildingType;
import dev.bobquest.alchemy.Alchemy;
import dev.bobquest.cooking.Meals;
import dev.bobquest.Config;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillCurve;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /bobquest skills [player]                       show skills (anyone, for themselves)
 * /bobquest skill set <player> <skill|all> <level> operators: jump to a level
 * /bobquest skill addxp <player> <skill> <xp>     operators: add raw XP
 * /bobquest reset <player>                        operators: wipe a player's skills
 * /bobquest xprate [multiplier]                   operators: show or change the XP multiplier live
 * /bobquest generate <type> [seed] [weathering]  operators: build a generated building in front of you
 * /bobquest town [seed] [weathering]             operators: plan and build a whole town in front of you
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class BobquestCommand {
    private static final DynamicCommandExceptionType UNKNOWN_BUILDING = new DynamicCommandExceptionType(
            id -> Component.translatable("bobquest.command.unknown_building", id));
    private static final com.mojang.brigadier.exceptions.SimpleCommandExceptionType NO_TOWN_SITE =
            new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(Component.translatable("bobquest.command.town_no_site"));
    private static final DynamicCommandExceptionType UNKNOWN_SKILL = new DynamicCommandExceptionType(
            id -> Component.translatable("bobquest.command.unknown_skill", id));

    private BobquestCommand() {
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bobquest")
                .then(Commands.literal("skills")
                        .executes(ctx -> showSkills(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> showSkills(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("skill")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.players())
                                        .then(skillArgument("all")
                                                .then(Commands.argument("level", IntegerArgumentType.integer(1, SkillCurve.MAX_LEVEL))
                                                        .executes(forEach(BobquestCommand::setLevel))))))
                        .then(Commands.literal("addxp")
                                .then(Commands.argument("player", EntityArgument.players())
                                        .then(skillArgument()
                                                .then(Commands.argument("xp", LongArgumentType.longArg(1))
                                                        .executes(forEach(BobquestCommand::addXp)))))))
                .then(Commands.literal("reset")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(BobquestCommand::reset)))
                .then(Commands.literal("places")
                        .executes(ctx -> showPlaces(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> showPlaces(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))
                        .then(Commands.literal("forget")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(BobquestCommand::forgetPlaces))))
                .then(Commands.literal("xprate")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.xprate",
                                    Config.SKILL_XP_MULTIPLIER.get()), false);
                            return 1;
                        })
                        .then(Commands.argument("multiplier", DoubleArgumentType.doubleArg(0, 100))
                                .executes(BobquestCommand::setXpRate)))
                .then(Commands.literal("generate")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("type", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        Arrays.stream(BuildingType.values()).map(BuildingType::id), builder))
                                .executes(ctx -> generate(ctx, ctx.getSource().getLevel().getRandom().nextInt(1_000_000), 0))
                                .then(Commands.argument("seed", LongArgumentType.longArg())
                                        .executes(ctx -> generate(ctx, LongArgumentType.getLong(ctx, "seed"), 0))
                                        .then(Commands.argument("weathering", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(0, 1))
                                                .executes(ctx -> generate(ctx, LongArgumentType.getLong(ctx, "seed"),
                                                        com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "weathering")))))))
                .then(Commands.literal("town")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> town(ctx, ctx.getSource().getLevel().getRandom().nextInt(1_000_000), 0.2f))
                        .then(Commands.argument("seed", LongArgumentType.longArg())
                                .executes(ctx -> town(ctx, LongArgumentType.getLong(ctx, "seed"), 0.2f))
                                .then(Commands.argument("weathering", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(0, 1))
                                        .executes(ctx -> town(ctx, LongArgumentType.getLong(ctx, "seed"),
                                                com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "weathering")))))));
    }

    /** Plans a town round a spot ahead of the caller, on the ground as it is, and builds it. */
    private static int town(CommandContext<CommandSourceStack> ctx, long seed, float weathering) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        var level = source.getLevel();
        var structure = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .get(Bobquest.id("hamlet"));
        if (!(structure instanceof dev.bobquest.structure.gen.TownStructure towns)) {
            throw NO_TOWN_SITE.create();
        }
        net.minecraft.core.Direction facing = net.minecraft.core.Direction.fromYRot(source.getRotation().y);
        BlockPos center = BlockPos.containing(source.getPosition()).relative(facing, 14);
        var town = towns.plan(seed, center.getX(), center.getZ(), new dev.bobquest.structure.gen.TownStructure.LiveGround(level), weathering);
        if (town == null) {
            throw NO_TOWN_SITE.create();
        }
        towns.placeWhole(level, town);
        String roles = Arrays.stream(dev.bobquest.structure.gen.TownPlanner.Role.values())
                .filter(role -> town.count(role) > 0)
                .map(role -> role.id() + " " + town.count(role))
                .collect(java.util.stream.Collectors.joining(", "));
        String again = "/bobquest town " + seed + " " + weathering;
        source.sendSuccess(() -> Component.translatable("bobquest.command.town", seed, roles,
                Component.literal(again).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent(
                                net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND, again)))), true);
        return 1;
    }

    /** Builds a generated building a few blocks in front of the caller, its door facing them. */
    private static int generate(CommandContext<CommandSourceStack> ctx, long seed, float weathering) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "type");
        BuildingType type = BuildingType.byId(id);
        if (type == null) {
            throw UNKNOWN_BUILDING.create(id);
        }
        CommandSourceStack source = ctx.getSource();
        net.minecraft.core.Direction facing = net.minecraft.core.Direction.fromYRot(source.getRotation().y);
        BlockPos doorAt = BlockPos.containing(source.getPosition()).relative(facing, 3);
        BuildingPlacer.place(source.getLevel(), type, seed, doorAt, facing.getOpposite(), weathering);
        String again = "/bobquest generate " + type.id() + " " + seed + (weathering > 0 ? " " + weathering : "");
        source.sendSuccess(() -> Component.translatable("bobquest.command.generated", type.id(), seed,
                Component.literal(again).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent(
                                net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND, again)))), true);
        return 1;
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> skillArgument(String... extra) {
        return Commands.argument("skill", StringArgumentType.word())
                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                        Arrays.stream(Skill.values()).map(Skill::id), Arrays.stream(extra)), builder));
    }

    private static Skill getSkill(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "skill");
        Skill skill = Skill.byId(id);
        if (skill == null) {
            throw UNKNOWN_SKILL.create(id);
        }
        return skill;
    }

    private static int showSkills(CommandSourceStack source, ServerPlayer player) {
        SkillData data = SkillService.data(player);
        source.sendSuccess(() -> Component.translatable("bobquest.command.skills_header", player.getDisplayName(),
                data.totalLevel(), data.perkPointsEarned()).withStyle(ChatFormatting.GOLD), false);
        for (Skill skill : Skill.values()) {
            int level = data.level(skill);
            MutableComponent line;
            if (level >= SkillCurve.MAX_LEVEL) {
                line = Component.translatable("bobquest.command.skill_line_max", skill.displayName(), level);
            } else {
                line = Component.translatable("bobquest.command.skill_line", skill.displayName(), level,
                        SkillCurve.xpIntoLevel(data.xp(skill)), SkillCurve.costOfNextLevel(level));
            }
            source.sendSuccess(() -> line, false);
        }
        return 1;
    }

    private static int showPlaces(CommandSourceStack source, ServerPlayer player) {
        List<Place> places = Discovery.data(player).places();
        source.sendSuccess(() -> Component.translatable("bobquest.command.places_header", player.getDisplayName(),
                places.size()).withStyle(ChatFormatting.GOLD), false);
        for (Place place : places) {
            BlockPos pos = place.approximatePos();
            source.sendSuccess(() -> Component.translatable("bobquest.command.place_line", place.name(),
                    pos.getX(), pos.getZ(), place.dimension().location().toString()), false);
        }
        return places.size();
    }

    private static int forgetPlaces(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        Discovery.data(player).clear();
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.places_forgotten", player.getDisplayName()), true);
        return 1;
    }

    /** Something a command does to one player. */
    interface PlayerAction {
        int run(CommandContext<CommandSourceStack> ctx, ServerPlayer player) throws CommandSyntaxException;
    }

    /** Runs the action on everyone the command's "player" argument picks, so that @a works. */
    static Command<CommandSourceStack> forEach(PlayerAction action) {
        return ctx -> {
            int result = 0;
            for (ServerPlayer player : EntityArgument.getPlayers(ctx, "player")) {
                result += action.run(ctx, player);
            }
            return result;
        };
    }

    private static int setLevel(CommandContext<CommandSourceStack> ctx, ServerPlayer player) throws CommandSyntaxException {
        int level = IntegerArgumentType.getInteger(ctx, "level");
        if ("all".equals(StringArgumentType.getString(ctx, "skill"))) {
            for (Skill each : Skill.values()) {
                SkillService.data(player).setLevel(each, level);
            }
            SkillService.changed(player);
            ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.set_all",
                    player.getDisplayName(), level), true);
            return 1;
        }
        Skill skill = getSkill(ctx);
        SkillService.data(player).setLevel(skill, level);
        SkillService.changed(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.set",
                player.getDisplayName(), skill.displayName(), level), true);
        return 1;
    }

    private static int addXp(CommandContext<CommandSourceStack> ctx, ServerPlayer player) throws CommandSyntaxException {
        Skill skill = getSkill(ctx);
        long xp = LongArgumentType.getLong(ctx, "xp");
        SkillData data = SkillService.data(player);
        data.setXp(skill, data.xp(skill) + xp);
        SkillService.changed(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.addxp",
                xp, skill.displayName(), player.getDisplayName(), data.level(skill)), true);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        SkillService.data(player).reset();
        Alchemy.data(player).reset();
        Alchemy.changed(player);
        Meals.data(player).reset();
        SkillService.changed(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.reset", player.getDisplayName()), true);
        return 1;
    }

    private static int setXpRate(CommandContext<CommandSourceStack> ctx) {
        double multiplier = DoubleArgumentType.getDouble(ctx, "multiplier");
        Config.SKILL_XP_MULTIPLIER.set(multiplier);
        Config.SKILL_XP_MULTIPLIER.save();
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.xprate_set", multiplier), true);
        return 1;
    }
}
