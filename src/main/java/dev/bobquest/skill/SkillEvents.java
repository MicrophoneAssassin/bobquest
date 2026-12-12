package dev.bobquest.skill;

import dev.bobquest.Bobquest;
import dev.bobquest.alchemy.Alchemy;
import dev.bobquest.alchemy.AlchemyBrewing;
import dev.bobquest.alchemy.IngredientEffect;
import dev.bobquest.cooking.CookingPotRecipe;
import dev.bobquest.cooking.Meals;
import dev.bobquest.magic.Spells;
import dev.bobquest.perk.AlchemyPerks;
import dev.bobquest.perk.FarmingPerks;
import dev.bobquest.perk.FishingPerks;
import dev.bobquest.perk.MiningPerks;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.perk.SmithingPerks;
import dev.bobquest.perk.WoodcuttingPerks;
import dev.bobquest.registry.ModAttachments;
import dev.bobquest.registry.ModDataMaps;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.brewing.PlayerBrewedPotionEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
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
    /** Mending XP per point of health a healing spell gives back to a player. */
    static final double XP_PER_HEALED = 9.0;
    /** Mending XP per point of mob damage that a protective spell stops. */
    static final double XP_PER_SHIELDED = 8.0;
    /** Summoned creatures earn their summoner this share of the combat XP, as Mending. */
    static final double SUMMON_FACTOR = 0.5;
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
    /** Alchemy XP per potion taken out of a brewing stand, plus more for each effect past the first. */
    static final double BREW_XP = 25.0;
    static final double EXTRA_EFFECT_XP = 15.0;
    /** Alchemy bonus the first time a player brews each kind of potion. */
    static final double NEW_POTION_XP = 100.0;
    /** Alchemy XP for learning an ingredient's effect. */
    static final double DISCOVER_XP = 50.0;
    /** Cooking XP per food item taken out of a furnace or smoker. Pot meals give the XP in their recipe. */
    static final double SMELT_FOOD_XP = 5.0;
    /** Cooking bonus the first time a player cooks each pot meal. */
    static final double NEW_MEAL_XP = 100.0;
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
        // A spell did the digging, whatever the caster holds: no XP and no perks.
        if (Spells.isDigging()) {
            consumePlaced(level, pos);
            return;
        }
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

    /** Gear worth this much crafting XP is iron or better, which castle goals count. */
    private static final double IRON_GEAR_XP = 50;

    @SubscribeEvent
    static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack crafted = event.getCrafting();
        if (!(event.getEntity() instanceof ServerPlayer player) || crafted.isEmpty() || !SmithingPerks.isGear(crafted)) {
            return;
        }
        if (earnsXp(player)) {
            SkillService.grant(player, Skill.SMITHING, SmithingPerks.craftXp(crafted) * crafted.getCount());
        }
        if (SmithingPerks.craftXp(crafted) >= IRON_GEAR_XP) {
            dev.bobquest.castle.CastleService.record(player.server, dev.bobquest.castle.CastleGoal.Type.GEAR, crafted.getCount());
        }
        SmithingPerks.onCrafted(player, crafted);
    }

    @SubscribeEvent
    static void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        ItemStack smelted = event.getSmelting();
        if (!(event.getEntity() instanceof ServerPlayer player) || !earnsXp(player)) {
            return;
        }
        if (smelted.is(Tags.Items.INGOTS)) {
            SkillService.grant(player, Skill.SMITHING, SMELT_INGOT_XP * smelted.getCount());
        } else if (smelted.has(DataComponents.FOOD)) {
            SkillService.grant(player, Skill.COOKING, SMELT_FOOD_XP * smelted.getCount());
        }
    }

    // ---- Cooking ----

    /** A cooking pot finished a batch that this player started. */
    public static void onPotCooked(ServerPlayer player, CookingPotRecipe recipe, ItemStack meal) {
        boolean first = Meals.data(player).countCooked(meal.getItem());
        dev.bobquest.castle.CastleService.record(player.server, dev.bobquest.castle.CastleGoal.Type.COOK, meal.getCount());
        if (earnsXp(player)) {
            SkillService.grant(player, Skill.COOKING, recipe.xp() + (first ? NEW_MEAL_XP : 0));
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

    // ---- Alchemy ----

    /**
     * A potion taken out of a brewing stand. Water and awkward potions give nothing, and each
     * potion counts once: putting it back and taking it again does nothing.
     */
    @SubscribeEvent
    static void onBrewed(PlayerBrewedPotionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack potion = AlchemyBrewing.takenStack(player, event.getStack());
        PotionContents contents = potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        if (AlchemyBrewing.isCredited(potion) || !contents.hasEffects()) {
            return;
        }
        int effects = 0;
        for (var ignored : contents.getAllEffects()) {
            effects++;
        }
        boolean first = Alchemy.data(player).firstBrew(AlchemyBrewing.kind(contents));
        if (earnsXp(player)) {
            SkillService.grant(player, Skill.ALCHEMY, BREW_XP + EXTRA_EFFECT_XP * Math.max(0, effects - 1) + (first ? NEW_POTION_XP : 0));
        }
        AlchemyPerks.onTaken(player, potion);
    }

    /** Right-clicking the air with a non-food ingredient tastes it. Food ingredients are learned by eating. */
    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (IngredientEffect.of(stack) == null || stack.has(DataComponents.FOOD)
                || event.getEntity().getCooldowns().isOnCooldown(stack.getItem())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        if (event.getEntity() instanceof ServerPlayer player) {
            Alchemy.taste(player, stack);
        }
    }

    @SubscribeEvent
    static void onFinishEating(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && IngredientEffect.of(event.getItem()) != null) {
            Alchemy.ate(player, event.getItem());
        }
    }

    /** Teaches a player an ingredient's effect. Gives Alchemy XP the first time. */
    public static boolean discoverIngredient(ServerPlayer player, Item item) {
        IngredientEffect effect = IngredientEffect.of(item);
        if (effect == null || !Alchemy.data(player).learn(item)) {
            return false;
        }
        Alchemy.changed(player);
        player.sendSystemMessage(Component.translatable("bobquest.alchemy.learned", item.getDescription(),
                effect.effect().value().getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (earnsXp(player)) {
            SkillService.grant(player, Skill.ALCHEMY, DISCOVER_XP);
        }
        return true;
    }

    // ---- Combat: blades, axes, archery, defense and sorcery, and mending's summons ----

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
            SkillService.grant(attacker.player(), attacker.skill(), damage * XP_PER_DAMAGE * mobFactor(target) * attacker.factor());
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity target = event.getEntity();
        Attacker attacker = attacker(event.getSource(), target);
        if (attacker != null) {
            double killXp = target.getMaxHealth() * XP_PER_KILL_HEALTH * mobFactor(target);
            SkillService.grant(attacker.player(), attacker.skill(), killXp * attacker.factor());
            dev.bobquest.party.PartyEvents.shareKill(attacker.player(), killXp);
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
        if (amount <= 0 || !earnsXp(defender) || !(source.getEntity() instanceof LivingEntity mob) || !givesCombatXp(mob)) {
            return;
        }
        float counted = Math.min(amount, defender.getMaxHealth());
        SkillService.grant(defender, Skill.DEFENSE, counted * XP_PER_DEFENDED * mobFactor(mob));
    }

    // ---- Mending: healing and protective spells ----

    /** A healing spell gave a player this much health back, not counting any past full health. */
    public static void healed(ServerPlayer healer, float restored) {
        if (restored > 0 && earnsXp(healer)) {
            SkillService.grant(healer, Skill.MENDING, restored * XP_PER_HEALED);
        }
    }

    /** A protective spell stopped this much damage. Only damage from mobs counts. */
    public static void shielded(ServerPlayer caster, DamageSource source, float stopped) {
        if (stopped > 0 && earnsXp(caster) && source.getEntity() instanceof LivingEntity mob && givesCombatXp(mob)) {
            SkillService.grant(caster, Skill.MENDING, stopped * XP_PER_SHIELDED * mobFactor(mob));
        }
    }

    /** {@code factor} is the share of the normal XP they get. */
    private record Attacker(ServerPlayer player, Skill skill, double factor) {
        Attacker(ServerPlayer player, Skill skill) {
            this(player, skill, 1.0);
        }
    }

    /** Fighting players, armor stands and creatures that players summoned gives no XP. */
    public static boolean givesCombatXp(LivingEntity target) {
        return !(target instanceof Player || target instanceof ArmorStand || Spells.isPlayersSummon(target));
    }

    /**
     * The player and skill credited for hurting {@code target}: a sword or axe in melee, an arrow they shot, a
     * spell (Sorcery, whatever the caster holds) or a creature they summoned (Mending).
     */
    private static Attacker attacker(DamageSource source, LivingEntity target) {
        if (!givesCombatXp(target)) {
            return null;
        }
        // Summons first: some of them hit with their summoner's spell damage.
        if (Spells.isFromSummon(source)) {
            return Spells.summonerBehind(source) instanceof ServerPlayer summoner && earnsXp(summoner)
                    ? new Attacker(summoner, Skill.MENDING, SUMMON_FACTOR) : null;
        }
        if (!(source.getEntity() instanceof ServerPlayer player) || !earnsXp(player)) {
            return null;
        }
        if (Spells.isSpell(source)) {
            return new Attacker(player, Skill.SORCERY);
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

    /** Whether a mob came from a monster spawner. */
    public static boolean fromSpawner(LivingEntity mob) {
        return mob.getPersistentData().getBoolean(SPAWNER_TAG);
    }

    private static double mobFactor(LivingEntity target) {
        return target.getPersistentData().getBoolean(SPAWNER_TAG) ? SPAWNER_MOB_FACTOR : 1.0;
    }
}
