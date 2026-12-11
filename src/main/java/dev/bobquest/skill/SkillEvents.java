package dev.bobquest.skill;

import dev.bobquest.Bobquest;
import dev.bobquest.perk.FarmingPerks;
import dev.bobquest.perk.FishingPerks;
import dev.bobquest.perk.MiningPerks;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.perk.SmithingPerks;
import dev.bobquest.perk.WoodcuttingPerks;
import dev.bobquest.registry.ModAttachments;
import dev.bobquest.registry.ModDataMaps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = Bobquest.MODID)
public final class SkillEvents {
    /** Combat XP per point of damage dealt. */
    static final double XP_PER_DAMAGE = 6.0;
    /** Kill bonus per point of the victim's max health. */
    static final double XP_PER_KILL_HEALTH = 2.5;
    /** Defense XP per point of mob damage blocked, absorbed or taken. */
    static final double XP_PER_DEFENDED = 5.0;
    /** Farming XP for harvesting a fully grown crop. Melons and pumpkins are in the block XP data map. */
    static final double CROP_XP = 10.0;
    /** Farming XP for breeding two animals. */
    static final double BREED_XP = 25.0;
    /** Fishing XP per catch, by what was caught. */
    static final double FISH_XP = 60.0;
    static final double TREASURE_XP = 150.0;
    static final double JUNK_XP = 20.0;
    /** Smithing XP per ingot taken out of a furnace. */
    static final double SMELT_INGOT_XP = 3.0;
    /** XP per level an anvil costs: Smithing for repairs, Enchanting when enchantments change. */
    static final double ANVIL_XP_PER_LEVEL = 25.0;
    static final double NETHERITE_UPGRADE_XP = 300.0;
    static final double TRIM_XP = 25.0;
    /** Mobs from monster spawners give a quarter of the XP. */
    static final double SPAWNER_MOB_FACTOR = 0.25;

    private static final String SPAWNER_TAG = Bobquest.MODID + ":from_spawner";

    private SkillEvents() {
    }

    // ---- Gathering: mining and woodcutting ----

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !earnsXp(player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        BlockState state = event.getState();
        // Crops are planted by players, but growing them is the work, so grown crops always count.
        if (FarmingPerks.isMatureCrop(state)) {
            consumePlaced(level, pos);
            SkillService.grant(player, Skill.FARMING, CROP_XP);
            PerkSupport.markNatural(level, pos);
            FarmingPerks.onHarvest(player, level, pos, state);
            return;
        }
        if (consumePlaced(level, pos)) {
            return;
        }
        SkillXp reward = state.getBlockHolder().getData(ModDataMaps.BLOCK_XP);
        if (reward != null && reward.xp() > 0 && player.hasCorrectToolForDrops(state)) {
            SkillService.grant(player, reward.skill(), reward.xp());
        }
        // Natural blocks get perk effects: drop bonuses when the drops are made, and chains.
        PerkSupport.markNatural(level, pos);
        MiningPerks.onNaturalBreak(player, level, pos, state);
        WoodcuttingPerks.onNaturalBreak(player, level, pos, state);
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player && event.getLevel() instanceof ServerLevel level) {
            markPlaced(level, event.getPos());
        }
    }

    /** Stone and cobblestone made by lava and water count as placed, so generators give no XP. */
    @SubscribeEvent
    static void onFluidMakesBlock(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            markPlaced(level, event.getPos());
        }
    }

    public static void markPlaced(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        if (chunk.getData(ModAttachments.PLACED_BLOCKS).add(pos)) {
            chunk.setUnsaved(true);
        }
    }

    /** True if a player or fluid made the block at pos. Forgets the position either way. */
    static boolean consumePlaced(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        if (!chunk.hasData(ModAttachments.PLACED_BLOCKS)) {
            return false;
        }
        boolean wasPlaced = chunk.getData(ModAttachments.PLACED_BLOCKS).remove(pos);
        if (wasPlaced) {
            chunk.setUnsaved(true);
        }
        return wasPlaced;
    }

    public static boolean isPlaced(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        return chunk.hasData(ModAttachments.PLACED_BLOCKS) && chunk.getData(ModAttachments.PLACED_BLOCKS).contains(pos);
    }

    // ---- Farming: breeding ----

    @SubscribeEvent
    static void onBreed(BabyEntitySpawnEvent event) {
        if (event.getCausedByPlayer() instanceof ServerPlayer player && earnsXp(player) && event.getChild() != null) {
            SkillService.grant(player, Skill.FARMING, BREED_XP);
        }
    }

    // ---- Fishing ----

    @SubscribeEvent
    static void onFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !earnsXp(player)) {
            return;
        }
        double xp = 0;
        for (ItemStack stack : event.getDrops()) {
            double value = FishingPerks.isFish(stack) ? FISH_XP : FishingPerks.isTreasure(stack) ? TREASURE_XP : JUNK_XP;
            xp = Math.max(xp, value);
        }
        if (xp > 0) {
            SkillService.grant(player, Skill.FISHING, xp);
        }
    }

    // ---- Smithing and enchanting ----

    @SubscribeEvent
    static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack crafted = event.getCrafting();
        if (!(event.getEntity() instanceof ServerPlayer player) || crafted.isEmpty() || !SmithingPerks.isGear(crafted)) {
            return;
        }
        if (earnsXp(player)) {
            SkillService.grant(player, Skill.SMITHING, SmithingPerks.craftXp(crafted) * crafted.getCount());
        }
        SmithingPerks.onCrafted(player, crafted);
    }

    @SubscribeEvent
    static void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        ItemStack smelted = event.getSmelting();
        if (event.getEntity() instanceof ServerPlayer player && earnsXp(player) && smelted.is(Tags.Items.INGOTS)) {
            SkillService.grant(player, Skill.SMITHING, SMELT_INGOT_XP * smelted.getCount());
        }
    }

    @SubscribeEvent
    static void onAnvil(AnvilRepairEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !earnsXp(player) || event.getRight().isEmpty()
                || !(player.containerMenu instanceof AnvilMenu anvil) || anvil.getCost() <= 0) {
            return;
        }
        boolean enchanted = !EnchantmentHelper.getEnchantmentsForCrafting(event.getOutput())
                .equals(EnchantmentHelper.getEnchantmentsForCrafting(event.getLeft()));
        SkillService.grant(player, enchanted ? Skill.ENCHANTING : Skill.SMITHING, anvil.getCost() * ANVIL_XP_PER_LEVEL);
    }

    /** Called by the smithing table mixin when a player takes an upgraded or trimmed item. */
    public static void onSmithingTable(Player player, ItemStack result) {
        if (player instanceof ServerPlayer serverPlayer && earnsXp(serverPlayer) && !result.isEmpty()) {
            boolean netherite = BuiltInRegistries.ITEM.getKey(result.getItem()).getPath().startsWith("netherite_");
            SkillService.grant(serverPlayer, Skill.SMITHING, netherite ? NETHERITE_UPGRADE_XP : TRIM_XP);
        }
    }

    // ---- Combat: blades, axes, archery and defense ----

    @SubscribeEvent
    static void onSpawn(FinalizeSpawnEvent event) {
        if (event.getSpawnType() == MobSpawnType.SPAWNER) {
            event.getEntity().getPersistentData().putBoolean(SPAWNER_TAG, true);
        }
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (target instanceof ServerPlayer defender) {
            // Damage a shield stopped is counted in onShieldBlock instead.
            defend(defender, event.getSource(), event.getOriginalDamage() - event.getBlockedDamage());
        }
        Attacker attacker = attacker(event.getSource(), target);
        if (attacker == null) {
            return;
        }
        float damage = Math.min(event.getNewDamage(), target.getMaxHealth());
        if (damage > 0) {
            SkillService.grant(attacker.player(), attacker.skill(), damage * XP_PER_DAMAGE * mobFactor(target));
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity target = event.getEntity();
        Attacker attacker = attacker(event.getSource(), target);
        if (attacker != null) {
            SkillService.grant(attacker.player(), attacker.skill(), target.getMaxHealth() * XP_PER_KILL_HEALTH * mobFactor(target));
        }
    }

    @SubscribeEvent
    static void onShieldBlock(LivingShieldBlockEvent event) {
        if (event.getBlocked() && event.getEntity() instanceof ServerPlayer defender) {
            defend(defender, event.getDamageSource(), event.getBlockedDamage());
        }
    }

    /** Defense XP for damage a mob tried to deal, whether armor, a shield or health took it. */
    private static void defend(ServerPlayer defender, DamageSource source, float amount) {
        if (amount <= 0 || !earnsXp(defender) || !(source.getEntity() instanceof LivingEntity mob)
                || mob instanceof Player || mob instanceof ArmorStand) {
            return;
        }
        float counted = Math.min(amount, defender.getMaxHealth());
        SkillService.grant(defender, Skill.DEFENSE, counted * XP_PER_DEFENDED * mobFactor(mob));
    }

    private record Attacker(ServerPlayer player, Skill skill) {
    }

    /**
     * The player and skill credited for hurting {@code target}: a sword or axe in melee, or an
     * arrow they shot. Players and armor stands give no combat XP.
     */
    private static Attacker attacker(DamageSource source, LivingEntity target) {
        if (target instanceof Player || target instanceof ArmorStand
                || !(source.getEntity() instanceof ServerPlayer player) || !earnsXp(player)) {
            return null;
        }
        if (source.getDirectEntity() == player) {
            Skill skill = combatSkill(player.getMainHandItem());
            return skill == null ? null : new Attacker(player, skill);
        }
        if (source.getDirectEntity() instanceof AbstractArrow && !(source.getDirectEntity() instanceof ThrownTrident)) {
            return new Attacker(player, Skill.ARCHERY);
        }
        return null;
    }

    /**
     * Only survival and adventure mode earn XP. Reads the game mode directly rather than
     * isCreative(), which the GameTest mock player hard-codes to true.
     */
    public static boolean earnsXp(ServerPlayer player) {
        return player.gameMode.isSurvival();
    }

    static Skill combatSkill(ItemStack weapon) {
        if (weapon.is(ItemTags.SWORDS)) {
            return Skill.BLADES;
        }
        if (weapon.is(ItemTags.AXES)) {
            return Skill.AXES;
        }
        return null;
    }

    private static double mobFactor(LivingEntity target) {
        return target.getPersistentData().getBoolean(SPAWNER_TAG) ? SPAWNER_MOB_FACTOR : 1.0;
    }
}
