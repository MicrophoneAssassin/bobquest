package dev.bobquest.perk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.GrindstoneEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEnchantItemEvent;

/** Effects of the Enchanting perk tree, and Enchanting XP from the enchanting table. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class EnchantingPerks {
    /** Attuned: the table picks enchantments as if it were this many levels stronger. Costs don't change. */
    static final int ATTUNED_BONUS = 3;
    static final double EMPOWER_CHANCE = 0.10;
    static final double EXTRA_ENCHANT_CHANCE = 0.25;
    static final int EXTRA_ENCHANT_LEVEL = 20;
    static final double DISENCHANTER = 2.0;
    static final int TOO_EXPENSIVE = 40;
    static final int FRUGAL_TOO_EXPENSIVE = 60;
    static final double ARCHMAGE_FREE_CHANCE = 0.10;
    /** Enchanting XP per level of the table option chosen (a level 30 enchant gives 300). */
    static final double XP_PER_TABLE_LEVEL = 10.0;

    private EnchantingPerks() {
    }

    // ---- Called from mixins ----

    /** The enchantment power the table uses to pick enchantments for this player. */
    public static int tablePower(Player player, int power) {
        return player != null && SkillService.hasPerk(player, PerkList.ENCHANTING_ATTUNED) ? power + ATTUNED_BONUS : power;
    }

    /** The anvil cost at which this player sees "Too Expensive". */
    public static int tooExpensiveAt(Player player) {
        if (player == null) {
            return TOO_EXPENSIVE;
        }
        double limit = SkillService.hasPerk(player, PerkList.ENCHANTING_FRUGAL_ANVIL) ? FRUGAL_TOO_EXPENSIVE : TOO_EXPENSIVE;
        // Thrifty Repairs lowers costs afterwards, so the limit applies to the cost actually paid.
        if (SkillService.hasPerk(player, PerkList.SMITHING_THRIFTY_REPAIRS)) {
            limit /= SmithingPerks.THRIFTY_REPAIRS;
        }
        return (int) Math.ceil(limit);
    }

    /** Overcharge: anvils can combine an enchantment to one level past its normal max. */
    public static int anvilMaxLevel(Player player, int maxLevel) {
        return player != null && SkillService.hasPerk(player, PerkList.ENCHANTING_OVERCHARGE) ? maxLevel + 1 : maxLevel;
    }

    // ---- Enchanting table ----

    /** The option a player just clicked, recorded by the enchanting menu mixin before the click is handled. */
    private record Choice(int option, int cost) {
    }

    private static final Map<UUID, Choice> CHOICES = new HashMap<>();

    /** Called by the mixin when a player clicks an enchanting option, before the table resets its costs. */
    public static void rememberChoice(Player player, int option, int[] costs) {
        if (player instanceof ServerPlayer && option >= 0 && option < costs.length) {
            CHOICES.put(player.getUUID(), new Choice(option, costs[option]));
        }
    }

    @SubscribeEvent
    static void onEnchant(PlayerEnchantItemEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Choice choice = CHOICES.remove(player.getUUID());
        ItemStack item = event.getEnchantedItem();
        RandomSource random = player.getRandom();
        if (SkillService.hasPerk(player, PerkList.ENCHANTING_EMPOWER) && PerkSupport.roll(random, EMPOWER_CHANCE)) {
            empower(item, random);
        }
        if (SkillService.hasPerk(player, PerkList.ENCHANTING_EXTRA_ENCHANT) && PerkSupport.roll(random, EXTRA_ENCHANT_CHANCE)) {
            addEnchant(player, item, random);
        }
        if (choice == null) {
            return;
        }
        if (SkillEvents.earnsXp(player)) {
            SkillService.grant(player, Skill.ENCHANTING, choice.cost() * XP_PER_TABLE_LEVEL);
        }
        int used = choice.option() + 1; // option N costs N+1 levels and N+1 lapis
        int refund = 0;
        if (SkillService.hasPerk(player, PerkList.ENCHANTING_ARCHMAGE) && PerkSupport.roll(random, ARCHMAGE_FREE_CHANCE)) {
            player.giveExperienceLevels(used);
            refund = used;
        } else if (SkillService.hasPerk(player, PerkList.ENCHANTING_THRIFTY_ENCHANTER)) {
            refund = 1;
        }
        if (refund > 0 && !player.hasInfiniteMaterials() && player.containerMenu instanceof EnchantmentMenu menu) {
            // The lapis is taken right after this event, so give it back once the click is done.
            int back = refund;
            PerkSupport.later(() -> refundLapis(player, menu, back));
        }
    }

    static void refundLapis(ServerPlayer player, EnchantmentMenu menu, int amount) {
        ItemStack back = new ItemStack(Items.LAPIS_LAZULI, amount);
        Slot lapis = menu.getSlot(1);
        if (player.containerMenu == menu && lapis.getItem().isEmpty()) {
            lapis.set(back);
        } else if (player.containerMenu == menu && lapis.getItem().is(Items.LAPIS_LAZULI)
                && lapis.getItem().getCount() + amount <= lapis.getItem().getMaxStackSize()) {
            lapis.getItem().grow(amount);
            lapis.setChanged();
        } else if (!player.getInventory().add(back)) {
            player.drop(back, false);
        }
    }

    /** Empower: one enchantment goes up a level, up to its normal max. */
    static void empower(ItemStack item, RandomSource random) {
        EnchantmentHelper.updateEnchantments(item, enchants -> {
            List<Holder<Enchantment>> upgradable = new ArrayList<>();
            for (Holder<Enchantment> holder : enchants.keySet()) {
                if (enchants.getLevel(holder) < holder.value().getMaxLevel()) {
                    upgradable.add(holder);
                }
            }
            if (!upgradable.isEmpty()) {
                Holder<Enchantment> pick = upgradable.get(random.nextInt(upgradable.size()));
                enchants.set(pick, enchants.getLevel(pick) + 1);
            }
        });
    }

    /** Extra Enchant: one more enchantment the table could have given, if one fits. */
    static void addEnchant(ServerPlayer player, ItemStack item, RandomSource random) {
        ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(item);
        // Books show as enchanted books by now; ask what a plain book could get.
        ItemStack asked = item.is(Items.ENCHANTED_BOOK) ? new ItemStack(Items.BOOK) : item;
        var pool = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getTag(EnchantmentTags.IN_ENCHANTING_TABLE);
        if (pool.isEmpty()) {
            return;
        }
        List<EnchantmentInstance> options = new ArrayList<>();
        for (EnchantmentInstance option : EnchantmentHelper.getAvailableEnchantmentResults(EXTRA_ENCHANT_LEVEL, asked, pool.get().stream())) {
            if (EnchantmentHelper.isEnchantmentCompatible(current.keySet(), option.enchantment)) {
                options.add(option);
            }
        }
        WeightedRandom.getRandomItem(random, options).ifPresent(choice ->
                EnchantmentHelper.updateEnchantments(item, enchants -> enchants.set(choice.enchantment, choice.level)));
    }

    // ---- Grindstone ----

    /** Disenchanter: the grindstone gives back twice the XP. */
    @SubscribeEvent
    static void onGrindstoneTake(GrindstoneEvent.OnTakeItem event) {
        if (event.getPlayer() != null && event.getXp() > 0 && SkillService.hasPerk(event.getPlayer(), PerkList.ENCHANTING_DISENCHANTER)) {
            event.setXp((int) Math.round(event.getXp() * DISENCHANTER));
        }
    }

    // ---- Bookworm (used by the loot modifier) ----

    /** Every enchantment on a looted book goes up a level, up to its normal max. */
    public static void upgradeBook(ItemStack book) {
        EnchantmentHelper.updateEnchantments(book, enchants -> {
            for (Holder<Enchantment> holder : new ArrayList<>(enchants.keySet())) {
                enchants.set(holder, Math.min(holder.value().getMaxLevel(), enchants.getLevel(holder) + 1));
            }
        });
    }
}
