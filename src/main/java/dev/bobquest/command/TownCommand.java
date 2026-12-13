package dev.bobquest.command;

import java.util.List;
import java.util.stream.Stream;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import dev.bobquest.Bobquest;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownLevel;
import dev.bobquest.town.TownService;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /bobquest towns                  list every claimed town (anyone)
 * /bobquest townlevel <level> [town]   operators: set a town's level (by default the one you stand in)
 * /bobquest townupgrade [town|all]     operators: raise a town one level, with the usual announcement
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class TownCommand {
    private static final SimpleCommandExceptionType NOT_IN_TOWN = new SimpleCommandExceptionType(
            Component.translatable("bobquest.command.not_in_town"));

    private static final SimpleCommandExceptionType NO_TOWNS = new SimpleCommandExceptionType(
            Component.translatable("bobquest.command.no_towns"));
    private static final DynamicCommandExceptionType UNKNOWN_TOWN = new DynamicCommandExceptionType(
            name -> Component.translatable("bobquest.command.unknown_town", name));
    private static final DynamicCommandExceptionType AT_TOP = new DynamicCommandExceptionType(
            max -> Component.translatable("bobquest.command.towns_at_top", max));

    private TownCommand() {
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bobquest")
                .then(Commands.literal("towns").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("townlevel")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("level", IntegerArgumentType.integer(1, TownLevel.max()))
                                .executes(ctx -> setLevel(ctx, here(ctx.getSource())))
                                .then(Commands.argument("town", StringArgumentType.greedyString())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(names(ctx.getSource()), b))
                                        .executes(ctx -> setLevel(ctx, named(ctx))))))
                .then(Commands.literal("townupgrade")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> upgrade(ctx.getSource(), List.of(here(ctx.getSource()))))
                        .then(Commands.argument("town", StringArgumentType.greedyString())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        Stream.concat(Stream.of("all"), names(ctx.getSource())), b))
                                .executes(ctx -> upgrade(ctx.getSource(), StringArgumentType.getString(ctx, "town").equals("all")
                                        ? TownService.towns(ctx.getSource().getServer()).all() : List.of(named(ctx)))))));
    }

    private static Stream<String> names(CommandSourceStack source) {
        return TownService.towns(source.getServer()).all().stream().map(Town::name);
    }

    /** The town the caller stands in. */
    private static Town here(CommandSourceStack source) throws CommandSyntaxException {
        Town town = TownService.at(source.getPlayerOrException());
        if (town == null) {
            throw NOT_IN_TOWN.create();
        }
        return town;
    }

    private static Town named(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "town");
        return TownService.towns(ctx.getSource().getServer()).all().stream()
                .filter(town -> town.name().equalsIgnoreCase(name)).findFirst()
                .orElseThrow(() -> UNKNOWN_TOWN.create(name));
    }

    private static int setLevel(CommandContext<CommandSourceStack> ctx, Town town) {
        int level = IntegerArgumentType.getInteger(ctx, "level");
        TownService.setLevel(ctx.getSource().getServer(), town, level);
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.town_level", town.name(), level), true);
        return level;
    }

    /** Raises each town one level, skipping those at the top. What was delivered towards that level is used up. */
    private static int upgrade(CommandSourceStack source, List<Town> towns) throws CommandSyntaxException {
        if (towns.isEmpty()) {
            throw NO_TOWNS.create();
        }
        List<Town> raised = towns.stream().filter(town -> town.level() < TownLevel.max()).toList();
        if (raised.isEmpty()) {
            throw AT_TOP.create(TownLevel.max());
        }
        raised.forEach(town -> TownService.levelUp(source.getServer(), town, List.of()));
        source.sendSuccess(() -> Component.translatable("bobquest.command.towns_upgraded", raised.size()), true);
        return raised.size();
    }

    private static int list(CommandSourceStack source) {
        var towns = TownService.towns(source.getServer()).all();
        if (towns.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("bobquest.command.no_towns"), false);
            return 0;
        }
        for (Town town : towns) {
            Component line = Component.literal(town.name()).withStyle(ChatFormatting.GOLD)
                    .append(Component.translatable("bobquest.command.town_line", town.level(), town.founderName(),
                            town.charter().getX(), town.charter().getY(), town.charter().getZ(),
                            town.dimension().location().getPath()).withStyle(ChatFormatting.GRAY));
            source.sendSuccess(() -> line, false);
        }
        return towns.size();
    }
}
