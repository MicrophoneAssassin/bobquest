package dev.bobquest.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import dev.bobquest.Bobquest;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownLevel;
import dev.bobquest.town.TownService;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /bobquest towns                  list every claimed town (anyone)
 * /bobquest townlevel <level>      operators: set the level of the town you stand in
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class TownCommand {
    private static final SimpleCommandExceptionType NOT_IN_TOWN = new SimpleCommandExceptionType(
            Component.translatable("bobquest.command.not_in_town"));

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
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    Town town = TownService.at(player);
                                    if (town == null) {
                                        throw NOT_IN_TOWN.create();
                                    }
                                    int level = IntegerArgumentType.getInteger(ctx, "level");
                                    TownService.setLevel(player.server, town, level);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.town_level", town.name(), level), true);
                                    return level;
                                }))));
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
