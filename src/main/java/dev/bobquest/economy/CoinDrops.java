package dev.bobquest.economy;

import dev.bobquest.artifact.ArtifactPerks;
import dev.bobquest.blessing.Blessing;
import dev.bobquest.blessing.Blessings;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.region.Regions;
import dev.bobquest.skill.SkillEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Hostile mobs a player kills sometimes drop a few copper, more in dangerous regions.
 * Mobs from spawners drop none, so mob farms don't print money.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class CoinDrops {
    /** Copper a mob drops at danger 1, before the danger level multiplies it. */
    static final int MIN_MOB_COPPER = 1;
    static final int MAX_MOB_COPPER = 2;

    private CoinDrops() {
    }

    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        LivingEntity mob = event.getEntity();
        if (!(mob instanceof Enemy) || !(mob.level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !SkillEvents.earnsXp(player) || SkillEvents.fromSpawner(mob)
                || !PerkSupport.roll(mob.getRandom(), Config.MOB_COIN_CHANCE.get())) {
            return;
        }
        int base = MIN_MOB_COPPER + mob.getRandom().nextInt(MAX_MOB_COPPER - MIN_MOB_COPPER + 1);
        double fortune = Blessings.has(player, Blessing.FORTUNE) ? Blessings.FORTUNE_COINS : 1.0;
        int amount = (int) Math.round(base * fortune * ArtifactPerks.mobCoins(level.getServer()) * Regions.danger(level, mob.blockPosition()));
        for (ItemStack stack : Coins.stacksFor(amount)) {
            ItemEntity item = new ItemEntity(level, mob.getX(), mob.getY(), mob.getZ(), stack);
            item.setDefaultPickUpDelay();
            event.getDrops().add(item);
        }
    }
}
