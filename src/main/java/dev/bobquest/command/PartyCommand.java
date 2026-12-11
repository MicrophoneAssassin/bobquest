package dev.bobquest.command;

import java.util.Arrays;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;

import dev.bobquest.Bobquest;
import dev.bobquest.network.PartyStatePayload;
import dev.bobquest.party.PartyRole;
import dev.bobquest.party.PartyService;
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
 * /bobquest party                    show your party, role and invites
 * /bobquest party invite <player>    invite someone (starts a party when they accept)
 * /bobquest party accept <player>    accept their invite
 * /bobquest party decline <player>
 * /bobquest party leave
 * /bobquest party kick <player>      leader only
 * /bobquest party role <role>        pick the role you play
 * Everyone can use these; the party screen does the same things.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class PartyCommand {
    private static final DynamicCommandExceptionType UNKNOWN_ROLE = new DynamicCommandExceptionType(
            id -> Component.translatable("bobquest.command.unknown_role", id));

    private PartyCommand() {
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bobquest").then(Commands.literal("party")
                .executes(ctx -> show(ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> result(PartyService.invite(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("accept").then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> result(PartyService.accept(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player").getUUID())))))
                .then(Commands.literal("decline").then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> result(PartyService.decline(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player").getUUID())))))
                .then(Commands.literal("leave")
                        .executes(ctx -> result(PartyService.leave(ctx.getSource().getPlayerOrException()))))
                .then(Commands.literal("kick").then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> result(PartyService.kick(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player").getUUID())))))
                .then(Commands.literal("role").then(Commands.argument("role", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(PartyRole.values()).map(PartyRole::key), builder))
                        .executes(PartyCommand::role)))));
    }

    private static int result(boolean ok) {
        return ok ? 1 : 0;
    }

    private static int role(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String key = StringArgumentType.getString(ctx, "role");
        PartyRole role = PartyRole.byKey(key);
        if (role == null) {
            throw UNKNOWN_ROLE.create(key);
        }
        return result(PartyService.setRole(ctx.getSource().getPlayerOrException(), role));
    }

    private static int show(ServerPlayer player) {
        PartyStatePayload state = PartyStatePayload.of(player);
        player.sendSystemMessage(Component.translatable("bobquest.party.your_role",
                state.role() == null ? Component.translatable("bobquest.role.none") : state.role().displayName().copy().withColor(state.role().color()))
                .withStyle(ChatFormatting.GOLD));
        if (!state.inParty()) {
            player.sendSystemMessage(Component.translatable("bobquest.party.none").withStyle(ChatFormatting.GRAY));
        }
        for (PartyStatePayload.Member m : state.members()) {
            MutableComponent line = Component.literal((m.leader() ? "★ " : "  ") + m.name() + "  ")
                    .withStyle(m.online() ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY);
            line.append(m.role() == null ? Component.translatable("bobquest.role.none").withStyle(ChatFormatting.GRAY)
                    : m.role().displayName().copy().withColor(m.role().color()));
            player.sendSystemMessage(line);
        }
        for (PartyStatePayload.Invite invite : state.invites()) {
            player.sendSystemMessage(Component.translatable("bobquest.party.open_invite", invite.name()).withStyle(ChatFormatting.YELLOW));
        }
        return 1;
    }
}
