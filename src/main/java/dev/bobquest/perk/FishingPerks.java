package dev.bobquest.perk;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.bobquest.Bobquest;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Effects of the Fishing perk tree.
 *
 * <p>The catch event's drop list is a copy that vanilla ignores, so extra catches are reeled in
 * here, and a replaced catch has its original stack emptied (an empty item entity vanishes).
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class FishingPerks {
    /** Extra chance per tick for the bite timer to tick twice. 0.11 is about 10% sooner. */
    static final double PATIENT_SPEEDUP = 0.11;
    /** At night or in the rain: about a third sooner on top. */
    static final double DEEP_WATERS_SPEEDUP = 0.5;
    static final double TREASURE_SENSE_LUCK = 1.0;
    static final double LUCKY_LINE_LUCK = 1.0;
    static final double BIG_CATCH_CHANCE = 0.20;
    static final double SUNKEN_RELICS_CHANCE = 0.15;
    static final int RELIC_ENCHANT_LEVEL = 30;
    static final double HOT_CATCH_CHANCE = 0.30;
    static final double NETCASTER_CHANCE = 0.15;
    static final double HEART_OF_THE_SEA_CHANCE = 0.01;

    static final ResourceLocation TREASURE_SENSE_ID = Bobquest.id("treasure_sense");
    static final ResourceLocation LUCKY_LINE_ID = Bobquest.id("lucky_line");

    private FishingPerks() {
    }

    static boolean holdingRod(Player player) {
        return player.getMainHandItem().is(Items.FISHING_ROD) || player.getOffhandItem().is(Items.FISHING_ROD);
    }

    public static boolean isFish(ItemStack stack) {
        return stack.is(ItemTags.FISHES);
    }

    /** Treasure from the fishing loot table: enchanted gear, books, name tags, saddles, nautilus shells. */
    public static boolean isTreasure(ItemStack stack) {
        return stack.isEnchanted() || stack.is(Items.ENCHANTED_BOOK) || stack.is(Items.NAME_TAG)
                || stack.is(Items.SADDLE) || stack.is(Items.NAUTILUS_SHELL);
    }

    // ---- While fishing ----

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // Luck feeds the fishing loot table, so these only apply with a rod in hand.
        boolean rod = holdingRod(player);
        PerkSupport.keepModifier(player, Attributes.LUCK, TREASURE_SENSE_ID, TREASURE_SENSE_LUCK,
                AttributeModifier.Operation.ADD_VALUE, rod && SkillService.hasPerk(player, PerkList.FISHING_TREASURE_SENSE));
        PerkSupport.keepModifier(player, Attributes.LUCK, LUCKY_LINE_ID, LUCKY_LINE_LUCK,
                AttributeModifier.Operation.ADD_VALUE, rod && SkillService.hasPerk(player, PerkList.FISHING_LUCKY_LINE));
        if (player.fishing != null) {
            speedUpBite(player, player.fishing);
        }
    }

    static void speedUpBite(ServerPlayer player, FishingHook hook) {
        double chance = 0.0;
        if (SkillService.hasPerk(player, PerkList.FISHING_PATIENT_ANGLER)) {
            chance += PATIENT_SPEEDUP;
        }
        if (SkillService.hasPerk(player, PerkList.FISHING_DEEP_WATERS)
                && (player.level().isNight() || player.level().isRaining())) {
            chance += DEEP_WATERS_SPEEDUP;
        }
        if (chance > 0 && hook.timeUntilLured > 1 && PerkSupport.roll(player.getRandom(), chance)) {
            hook.timeUntilLured--;
        }
    }

    // ---- The catch ----

    @SubscribeEvent
    static void onFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        FishingHook hook = event.getHookEntity();
        RandomSource random = level.getRandom();
        List<ItemStack> fish = new ArrayList<>();
        List<ItemStack> other = new ArrayList<>();
        for (ItemStack stack : event.getDrops()) {
            (isFish(stack) ? fish : other).add(stack);
        }

        if (!fish.isEmpty()) {
            int extra = 0;
            if (SkillService.hasPerk(player, PerkList.FISHING_BIG_CATCH) && PerkSupport.roll(random, BIG_CATCH_CHANCE)) {
                extra += 1;
            }
            if (SkillService.hasPerk(player, PerkList.FISHING_NETCASTER) && PerkSupport.roll(random, NETCASTER_CHANCE)) {
                extra += 1 + random.nextInt(2);
            }
            boolean cook = SkillService.hasPerk(player, PerkList.FISHING_HOT_CATCH) && PerkSupport.roll(random, HOT_CATCH_CHANCE);
            for (ItemStack stack : fish) {
                Optional<ItemStack> cooked = cook ? PerkSupport.smelted(level, stack) : Optional.empty();
                if (cooked.isPresent()) {
                    int total = cooked.get().getCount() * (1 + extra);
                    stack.setCount(0);
                    reelIn(level, hook, player, cooked.get().copyWithCount(total));
                } else if (extra > 0) {
                    reelIn(level, hook, player, stack.copyWithCount(stack.getCount() * extra));
                }
            }
        }

        // Sunken Relics: junk sometimes turns out to be an enchanted book.
        if (SkillService.hasPerk(player, PerkList.FISHING_SUNKEN_RELICS)) {
            for (ItemStack stack : other) {
                if (!isTreasure(stack) && PerkSupport.roll(random, SUNKEN_RELICS_CHANCE)) {
                    stack.setCount(0);
                    reelIn(level, hook, player, randomBook(level, random));
                    break;
                }
            }
        }

        if (SkillService.hasPerk(player, PerkList.FISHING_OLD_SALT) && PerkSupport.roll(random, HEART_OF_THE_SEA_CHANCE)) {
            reelIn(level, hook, player, new ItemStack(Items.HEART_OF_THE_SEA));
        }
    }

    static ItemStack randomBook(ServerLevel level, RandomSource random) {
        var lootable = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getTag(EnchantmentTags.ON_RANDOM_LOOT);
        return EnchantmentHelper.enchantItem(random, new ItemStack(Items.BOOK), RELIC_ENCHANT_LEVEL, level.registryAccess(), lootable);
    }

    /** Throws an item from the hook to the player, the way vanilla delivers a catch. */
    static void reelIn(ServerLevel level, FishingHook hook, Player player, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, hook.getX(), hook.getY(), hook.getZ(), stack);
        double dx = player.getX() - hook.getX();
        double dy = player.getY() - hook.getY();
        double dz = player.getZ() - hook.getZ();
        item.setDeltaMovement(dx * 0.1, dy * 0.1 + Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * 0.08, dz * 0.1);
        level.addFreshEntity(item);
    }
}
