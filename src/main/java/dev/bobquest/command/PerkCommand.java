package dev.bobquest.command;

import java.util.Arrays;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;

import dev.bobquest.Bobquest;
import dev.bobquest.perk.Perk;
import dev.bobquest.perk.PerkSlot;
import dev.bobquest.perk.Perks;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Until the skill screen exists, perks are spent through chat:
 * /bobquest perks [player]            points and unlocked perks
 * /bobquest perk tree <skill>         clickable tree for one skill
 * /bobquest perk info <perk>          what a perk does and needs
 * /bobquest perk unlock <perk>        spend a point
 * /bobquest perk reset [player]       operators: refund all perk points
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class PerkCommand {
    private static final DynamicCommandExceptionType UNKNOWN_PERK = new DynamicCommandExceptionType(
            id -> Component.translatable("bobquest.command.unknown_perk", id));
    private static final DynamicCommandExceptionType UNKNOWN_SKILL = new DynamicCommandExceptionType(
            id -> Component.translatable("bobquest.command.unknown_skill", id));

    private PerkCommand() {
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bobquest")
                .then(Commands.literal("perks")
                        .executes(ctx -> showPerks(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> showPerks(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("perk")
                        .then(Commands.literal("tree")
                                .then(Commands.argument("skill", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(Skill.values()).map(Skill::id), b))
                                        .executes(PerkCommand::showTree)))
                        .then(Commands.literal("info")
                                .then(perkArgument().executes(PerkCommand::info)))
                        .then(Commands.literal("unlock")
                                .then(perkArgument().executes(PerkCommand::unlock)))
                        .then(Commands.literal("reset")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> reset(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> reset(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> perkArgument() {
        // Perk ids contain a dot (mining.vein_miner), so read until the next space.
        return Commands.argument("perk", StringArgumentType.string())
                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                        java.util.stream.StreamSupport.stream(Perks.all().spliterator(), false).map(Perk::id), b));
    }

    private static Perk getPerk(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "perk");
        Perk perk = Perks.byId(id);
        if (perk == null) {
            throw UNKNOWN_PERK.create(id);
        }
        return perk;
    }

    private static int showPerks(CommandSourceStack source, ServerPlayer player) {
        SkillData data = SkillService.data(player);
        source.sendSuccess(() -> Component.translatable("bobquest.command.perks_header", player.getDisplayName(),
                data.perkPointsEarned(), data.perkPointsSpent(), data.perkPointsUnspent()).withStyle(ChatFormatting.GOLD), false);
        if (data.unlockedPerks().isEmpty()) {
            source.sendSuccess(() -> Component.translatable("bobquest.command.perks_none").withStyle(ChatFormatting.GRAY), false);
        }
        for (String id : data.unlockedPerks()) {
            Perk perk = Perks.byId(id);
            source.sendSuccess(() -> Component.literal("  ").append(perk.skill().displayName()).append(": ")
                    .append(perkLabel(perk, data)), false);
        }
        return 1;
    }

    private static int showTree(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "skill");
        Skill skill = Skill.byId(id);
        if (skill == null) {
            throw UNKNOWN_SKILL.create(id);
        }
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        SkillData data = SkillService.data(player);
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> Component.translatable("bobquest.command.tree_header", skill.displayName(),
                data.level(skill), data.perkPointsUnspent()).withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.translatable("bobquest.command.tree_sides",
                Component.translatable("perk_side.bobquest." + skill.id() + ".a"),
                Component.translatable("perk_side.bobquest." + skill.id() + ".b")).withStyle(ChatFormatting.GRAY), false);
        // Top row first, like a tree read from the capstone down.
        PerkSlot[][] rows = {
                {PerkSlot.CAP},
                {PerkSlot.A3, PerkSlot.B3},
                {PerkSlot.A2, PerkSlot.MID, PerkSlot.B2},
                {PerkSlot.A1, PerkSlot.B1},
                {PerkSlot.ROOT}
        };
        for (PerkSlot[] row : rows) {
            MutableComponent line = Component.literal(String.format("  Lv %2d  ", row[0].requiredLevel()))
                    .withStyle(ChatFormatting.DARK_GRAY);
            for (int i = 0; i < row.length; i++) {
                if (i > 0) {
                    line.append(Component.literal("   ").withStyle(ChatFormatting.DARK_GRAY));
                }
                line.append(perkLabel(Perks.get(skill, row[i]), data));
            }
            source.sendSuccess(() -> line, false);
        }
        source.sendSuccess(() -> Component.translatable("bobquest.command.tree_legend").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    /** A perk name colored by status, with its description on hover and the unlock command on click. */
    private static MutableComponent perkLabel(Perk perk, SkillData data) {
        SkillData.UnlockResult status = data.canUnlock(perk);
        String mark;
        ChatFormatting color;
        if (status == SkillData.UnlockResult.ALREADY_UNLOCKED) {
            mark = "✔ ";
            color = ChatFormatting.GREEN;
        } else if (status == SkillData.UnlockResult.OK) {
            mark = "◆ ";
            color = ChatFormatting.YELLOW;
        } else if (status == SkillData.UnlockResult.NO_POINTS) {
            mark = "◇ ";
            color = ChatFormatting.WHITE;
        } else {
            mark = "○ ";
            color = ChatFormatting.DARK_GRAY;
        }
        MutableComponent hover = Component.empty()
                .append(perk.displayName().copy().withStyle(ChatFormatting.GOLD))
                .append("\n").append(perk.description())
                .append("\n").append(Component.translatable("bobquest.command.perk_needs", perk.skill().displayName(),
                        perk.slot().requiredLevel()).withStyle(ChatFormatting.GRAY));
        if (!perk.active()) {
            hover.append("\n").append(Component.translatable("bobquest.command.perk_inactive").withStyle(ChatFormatting.RED));
        }
        hover.append("\n").append(Component.literal(perk.id()).withStyle(ChatFormatting.DARK_GRAY));
        return Component.literal(mark).append(perk.displayName()).withStyle(Style.EMPTY.withColor(color)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/bobquest perk unlock " + perk.id())));
    }

    private static int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Perk perk = getPerk(ctx);
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> perk.displayName().copy().withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" (" + perk.id() + ")").withStyle(ChatFormatting.DARK_GRAY)), false);
        source.sendSuccess(() -> perk.description().copy(), false);
        source.sendSuccess(() -> Component.translatable("bobquest.command.perk_needs", perk.skill().displayName(),
                perk.slot().requiredLevel()).withStyle(ChatFormatting.GRAY), false);
        if (!perk.active()) {
            source.sendSuccess(() -> Component.translatable("bobquest.command.perk_inactive").withStyle(ChatFormatting.RED), false);
        }
        return 1;
    }

    private static int unlock(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Perk perk = getPerk(ctx);
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        SkillData data = SkillService.data(player);
        SkillData.UnlockResult result = data.unlock(perk);
        if (result != SkillData.UnlockResult.OK) {
            ctx.getSource().sendFailure(Component.translatable("bobquest.unlock." + result.name().toLowerCase(),
                    perk.displayName(), perk.skill().displayName(), perk.slot().requiredLevel()));
            return 0;
        }
        SkillService.changed(player);
        player.playNotifySound(SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8f, 1.2f);
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.unlock.ok", perk.displayName(),
                data.perkPointsUnspent()).withStyle(ChatFormatting.GREEN), false);
        if (!perk.active()) {
            ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.perk_inactive")
                    .withStyle(ChatFormatting.RED), false);
        }
        return 1;
    }

    private static int reset(CommandSourceStack source, ServerPlayer player) {
        int refunded = SkillService.data(player).resetPerks();
        SkillService.changed(player);
        source.sendSuccess(() -> Component.translatable("bobquest.command.perk_reset", player.getDisplayName(), refunded), true);
        return 1;
    }
}
