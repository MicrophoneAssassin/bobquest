package dev.bobquest.command;

import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.bobquest.blessing.Blessing;
import dev.bobquest.blessing.Blessings;
import dev.bobquest.structure.StarterTavern;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.item.SpellBook;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Collection;
import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;

import dev.bobquest.Bobquest;
import dev.bobquest.dungeon.DungeonWarp;
import dev.bobquest.economy.Coins;
import dev.bobquest.gear.FoundGear;
import dev.bobquest.gear.GearBonus;
import dev.bobquest.gear.Unique;
import dev.bobquest.perk.Perk;
import dev.bobquest.perk.Perks;
import dev.bobquest.perk.SmithingPerks;
import dev.bobquest.refill.Refills;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Shortcuts for testing, all for operators:
 * /bobquest perk points <player> <amount>     give (or take, if negative) perk points
 * /bobquest perk grant <player> <perk|all>    unlock perks for free, ignoring level and order
 * /bobquest kit <kit> [players]               hand out a kit: adventurer or crafter (the tavern chests), iron, mage, wands,
 *                                             artifacts, or test (nearly everything, in shulker boxes: TestKit); @a for everyone
 * /bobquest bonus <bonus>                     make the plain gear in your hand Superior, with that bonus
 * /bobquest unique <unique|all> [players]     hand out a unique item, without counting it as found
 * /bobquest coins <player> <amount>           give coins, worth that many copper
 * /bobquest bless <blessing> [player]         give a shrine blessing, replacing the current one
 * /bobquest refill                            let every cleared place refill as soon as nobody is in it
 * /bobquest spawnshrines                      build the three starter tavern shrines (for worlds made before them)
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class TestingCommand {
    public static final List<String> KITS = List.of("adventurer", "crafter", "iron", "mage", "wands", "artifacts", TestKit.NAME);
    private static final DynamicCommandExceptionType UNKNOWN_PERK = new DynamicCommandExceptionType(
            id -> Component.translatable("bobquest.command.unknown_perk", id));
    private static final DynamicCommandExceptionType UNKNOWN_KIT = new DynamicCommandExceptionType(
            id -> Component.translatable("bobquest.command.unknown_kit", id));

    private static final DynamicCommandExceptionType UNKNOWN_BLESSING = new DynamicCommandExceptionType(
            id -> Component.translatable("bobquest.command.unknown_blessing", id));
    private static final DynamicCommandExceptionType UNKNOWN_UNIQUE = new DynamicCommandExceptionType(
            id -> Component.translatable("bobquest.command.unknown_unique", id));
    private static final SimpleCommandExceptionType NO_BONUS = new SimpleCommandExceptionType(
            Component.translatable("bobquest.command.no_bonus"));
    private static final SimpleCommandExceptionType NO_TAVERN = new SimpleCommandExceptionType(
            Component.translatable("bobquest.command.no_tavern"));

    private TestingCommand() {
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bobquest")
                .then(Commands.literal("perk")
                        .then(Commands.literal("points")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("player", EntityArgument.players())
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(-1000, 1000))
                                                .executes(BobquestCommand.forEach(TestingCommand::points)))))
                        .then(Commands.literal("grant")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("player", EntityArgument.players())
                                        .then(Commands.argument("perk", StringArgumentType.string())
                                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                                                        java.util.stream.Stream.of("all"),
                                                        java.util.stream.StreamSupport.stream(Perks.all().spliterator(), false).map(Perk::id)), b))
                                                .executes(BobquestCommand.forEach(TestingCommand::grant))))))
                .then(Commands.literal("kit")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("kit", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(KITS, b))
                                .executes(ctx -> kit(ctx, List.of(ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(ctx -> kit(ctx, EntityArgument.getPlayers(ctx, "players"))))))
                .then(Commands.literal("refill")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            int places = Refills.skipWait(ctx.getSource().getServer());
                            DungeonWarp.refill(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.refill", places), true);
                            return places;
                        }))
                .then(Commands.literal("bonus")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("bonus", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(GearBonus.fitting(
                                        ctx.getSource().getPlayerOrException().getMainHandItem()).stream().map(GearBonus::id), b))
                                .executes(TestingCommand::bonus)))
                .then(Commands.literal("unique")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("unique", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                                        java.util.stream.Stream.of("all"), java.util.Arrays.stream(Unique.values()).map(Unique::id)), b))
                                .executes(ctx -> unique(ctx, List.of(ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(ctx -> unique(ctx, EntityArgument.getPlayers(ctx, "players"))))))
                .then(Commands.literal("coins")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1_000_000))
                                        .executes(BobquestCommand.forEach(TestingCommand::coins)))))
                .then(Commands.literal("bless")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("blessing", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(Blessing.values()).map(Blessing::id), b))
                                .executes(ctx -> bless(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.players())
                                        .executes(BobquestCommand.forEach(TestingCommand::bless)))))
                .then(Commands.literal("spawnshrines")
                        .requires(src -> src.hasPermission(2))
                        .executes(TestingCommand::spawnShrines)));
    }

    private static int points(CommandContext<CommandSourceStack> ctx, ServerPlayer player) throws CommandSyntaxException {
        int amount = IntegerArgumentType.getInteger(ctx, "amount");
        SkillData data = SkillService.data(player);
        data.addBonusPoints(amount);
        SkillService.changed(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.perk_points",
                amount, player.getDisplayName(), data.perkPointsUnspent()), true);
        return 1;
    }

    private static int grant(CommandContext<CommandSourceStack> ctx, ServerPlayer player) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "perk");
        int granted;
        if ("all".equals(id)) {
            granted = 0;
            for (Perk perk : Perks.all()) {
                granted += grantFree(player, perk) ? 1 : 0;
            }
        } else {
            Perk perk = Perks.byId(id);
            if (perk == null) {
                throw UNKNOWN_PERK.create(id);
            }
            granted = grantFree(player, perk) ? 1 : 0;
        }
        SkillService.changed(player);
        int count = granted;
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.perk_grant",
                count, player.getDisplayName()), true);
        return count;
    }

    /** Unlocks a perk and adds the point it takes, so the player's unspent points stay the same. */
    public static boolean grantFree(ServerPlayer player, Perk perk) {
        SkillData data = SkillService.data(player);
        if (data.hasPerk(perk.id())) {
            return false;
        }
        data.grantPerk(perk.id());
        data.addBonusPoints(1);
        return true;
    }

    private static int kit(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) throws CommandSyntaxException {
        String kit = StringArgumentType.getString(ctx, "kit");
        if (!KITS.contains(kit)) {
            throw UNKNOWN_KIT.create(kit);
        }
        int items = 0;
        for (ServerPlayer player : players) {
            items = giveKit(player, kit);
        }
        Component name = Component.translatable("bobquest.kit." + kit);
        Component message = players.size() == 1
                ? Component.translatable("bobquest.command.kit", name, players.iterator().next().getDisplayName(), items)
                : Component.translatable("bobquest.command.kit.many", name, players.size());
        ctx.getSource().sendSuccess(() -> message, true);
        return players.size();
    }

    /**
     * Gives the player a kit and returns how many stacks it was. Armor, shields and spellbooks go on if
     * that slot is free; everything else goes in the inventory, and what doesn't fit is dropped.
     */
    public static int giveKit(ServerPlayer player, String kit) {
        List<ItemStack> stacks = kit.equals(TestKit.NAME) ? TestKit.stacks(player) : rollKit(player, kit);
        for (ItemStack stack : stacks) {
            if (stack.getItem() instanceof SpellBook && Utils.getPlayerSpellbookStack(player) == null) {
                Utils.setPlayerSpellbookStack(player, stack);
                continue;
            }
            EquipmentSlot slot = player.getEquipmentSlotForItem(stack);
            if (slot != EquipmentSlot.MAINHAND && player.getItemBySlot(slot).isEmpty()) {
                player.setItemSlot(slot, stack);
            } else {
                player.getInventory().placeItemBackInInventory(stack);
            }
        }
        return stacks.size();
    }

    /** What's in a kit, from its loot table. */
    static List<ItemStack> rollKit(ServerPlayer player, String kit) {
        ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, Bobquest.id("kits/" + kit));
        LootTable table = player.server.reloadableRegistries().getLootTable(key);
        LootParams params = new LootParams.Builder(player.serverLevel())
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.CHEST);
        return table.getRandomItems(params);
    }

    private static int bless(CommandContext<CommandSourceStack> ctx, ServerPlayer player) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "blessing");
        Blessing blessing = java.util.Arrays.stream(Blessing.values()).filter(b -> b.id().equals(id)).findFirst()
                .orElseThrow(() -> UNKNOWN_BLESSING.create(id));
        Blessings.bless(player, blessing);
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.bless",
                player.getDisplayName(), blessing.title()), true);
        return 1;
    }

    private static int bonus(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ItemStack held = ctx.getSource().getPlayerOrException().getMainHandItem();
        GearBonus bonus = GearBonus.byId(StringArgumentType.getString(ctx, "bonus"));
        if (bonus == null || !FoundGear.isGear(held) || !bonus.fits(held) || SmithingPerks.qualityOf(held) != null) {
            throw NO_BONUS.create();
        }
        FoundGear.makeSuperior(held, bonus);
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.bonus", held.getDisplayName(), bonus.title()), true);
        return 1;
    }

    private static int unique(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "unique");
        Unique one = Unique.byId(id);
        if (one == null && !id.equals("all")) {
            throw UNKNOWN_UNIQUE.create(id);
        }
        List<Unique> uniques = one == null ? List.of(Unique.values()) : List.of(one);
        for (ServerPlayer player : players) {
            uniques.forEach(unique -> player.getInventory().placeItemBackInInventory(new ItemStack(unique.item())));
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.unique", uniques.size(), players.size()), true);
        return players.size();
    }

    private static int spawnShrines(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerLevel level = ctx.getSource().getServer().overworld();
        BlockPos spawn = StarterTavern.spawn(level).orElseThrow(NO_TAVERN::create);
        List<BlockPos> altars = StarterTavern.buildShrines(level, spawn);
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.spawnshrines",
                altars.getFirst().getX(), altars.getFirst().getY(), altars.getFirst().getZ()), true);
        return altars.size();
    }

    private static int coins(CommandContext<CommandSourceStack> ctx, ServerPlayer player) throws CommandSyntaxException {
        int amount = IntegerArgumentType.getInteger(ctx, "amount");
        Coins.give(player, amount);
        ctx.getSource().sendSuccess(() -> Component.translatable("bobquest.command.coins",
                amount, player.getDisplayName()), true);
        return 1;
    }
}
