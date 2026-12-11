package dev.bobquest.perk;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.alchemy.AlchemyBrewing;
import dev.bobquest.alchemy.IngredientEffect;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

/**
 * Effects of the Alchemy perk tree. Potion perks apply when a player takes a potion out of a
 * brewing stand (see {@link SkillEvents}), once per potion.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class AlchemyPerks {
    static final double POTENT_FACTOR = 1.25;
    static final double TOXICOLOGY_FACTOR = 1.5;
    static final double CONCENTRATE_CHANCE = 0.25;
    static final double GATHERER_CHANCE = 0.25;
    static final double GRAND_ALCHEMIST_CHANCE = 0.15;
    /** Splash potions normally reach 4 blocks; Splash Expert reaches this far. */
    static final double SPLASH_EXPERT_RANGE = 6.0;
    static final double VANILLA_SPLASH_RANGE = 4.0;
    static final float SPLASH_EXPERT_CLOUD_FACTOR = 1.5f;

    private AlchemyPerks() {
    }

    // ---- Taking a potion out of the brewing stand ----

    /** Applies potion perks to the real taken stack and marks it so it never counts again. */
    public static void onTaken(ServerPlayer player, ItemStack potion) {
        RandomSource random = player.getRandom();
        PotionContents contents = potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        List<MobEffectInstance> effects = new ArrayList<>();
        contents.forEachEffect(effects::add);
        boolean changed = false;

        if (SkillService.hasPerk(player, PerkList.ALCHEMY_PURITY) && effects.stream().anyMatch(e -> isHelpful(e.getEffect()))) {
            changed |= effects.removeIf(e -> isHarmful(e.getEffect()));
        }
        if (SkillService.hasPerk(player, PerkList.ALCHEMY_POTENT)) {
            changed |= scaleDurations(effects, POTENT_FACTOR, false);
        }
        if (SkillService.hasPerk(player, PerkList.ALCHEMY_TOXICOLOGY)) {
            changed |= scaleDurations(effects, TOXICOLOGY_FACTOR, true);
        }
        if (SkillService.hasPerk(player, PerkList.ALCHEMY_CONCENTRATE) && PerkSupport.roll(random, CONCENTRATE_CHANCE)) {
            effects.replaceAll(e -> copy(e, e.getDuration(), e.getAmplifier() + 1));
            changed = true;
        }
        if (changed) {
            AlchemyBrewing.setEffects(potion, effects);
        }

        if (SkillService.hasPerk(player, PerkList.ALCHEMY_EXPERIMENTER)) {
            AlchemyBrewing.Recipe recipe = AlchemyBrewing.recipeOf(potion);
            if (recipe != null) {
                for (ResourceLocation id : recipe.ingredients()) {
                    SkillEvents.discoverIngredient(player, BuiltInRegistries.ITEM.get(id));
                }
            }
        }

        AlchemyBrewing.markCredited(potion);
        if (SkillService.hasPerk(player, PerkList.ALCHEMY_GRAND_ALCHEMIST) && PerkSupport.roll(random, GRAND_ALCHEMIST_CHANCE)) {
            ItemStack extra = potion.copy();
            if (!player.getInventory().add(extra)) {
                player.drop(extra, false);
            }
        }
    }

    static boolean isHelpful(Holder<MobEffect> effect) {
        return effect.value().getCategory() == MobEffectCategory.BENEFICIAL;
    }

    static boolean isHarmful(Holder<MobEffect> effect) {
        return effect.value().getCategory() == MobEffectCategory.HARMFUL;
    }

    private static boolean scaleDurations(List<MobEffectInstance> effects, double factor, boolean harmfulOnly) {
        boolean changed = false;
        for (int i = 0; i < effects.size(); i++) {
            MobEffectInstance effect = effects.get(i);
            if (effect.getEffect().value().isInstantenous() || (harmfulOnly && !isHarmful(effect.getEffect()))) {
                continue;
            }
            int duration = effect.mapDuration(ticks -> (int) Math.round(ticks * factor));
            effects.set(i, copy(effect, duration, effect.getAmplifier()));
            changed = true;
        }
        return changed;
    }

    private static MobEffectInstance copy(MobEffectInstance effect, int duration, int amplifier) {
        return new MobEffectInstance(effect.getEffect(), duration, amplifier, effect.isAmbient(), effect.isVisible(), effect.showIcon());
    }

    // ---- Gatherer: picked ingredients sometimes drop double ----

    static void onDrops(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state, List<ItemEntity> drops) {
        if (drops.isEmpty() || !SkillService.hasPerk(player, PerkList.ALCHEMY_GATHERER)
                || !PerkSupport.roll(level.getRandom(), GATHERER_CHANCE)) {
            return;
        }
        List<ItemEntity> copies = new ArrayList<>();
        for (ItemEntity drop : drops) {
            if (IngredientEffect.of(drop.getItem()) != null) {
                copies.add(PerkSupport.dropAt(level, pos, drop.getItem().copy()));
            }
        }
        drops.addAll(copies);
    }

    // ---- Splash Expert: bigger splashes and clouds ----

    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion thrown) || !(thrown.level() instanceof ServerLevel level)
                || !(thrown.getOwner() instanceof ServerPlayer player) || thrown.getItem().is(Items.LINGERING_POTION)
                || !SkillService.hasPerk(player, PerkList.ALCHEMY_SPLASH_EXPERT)) {
            return;
        }
        PotionContents contents = thrown.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        if (contents.is(Potions.WATER) || !contents.hasEffects()) {
            return;
        }
        splashFarther(level, thrown, player, contents);
    }

    /** Vanilla covers the first 4 blocks; this reaches the ring out to 6, fading with distance. */
    static void splashFarther(ServerLevel level, ThrownPotion thrown, ServerPlayer player, PotionContents contents) {
        AABB area = thrown.getBoundingBox().inflate(SPLASH_EXPERT_RANGE, 3.0, SPLASH_EXPERT_RANGE);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            double distance = Math.sqrt(thrown.distanceToSqr(target));
            if (!target.isAffectedByPotions() || distance < VANILLA_SPLASH_RANGE || distance >= SPLASH_EXPERT_RANGE) {
                continue;
            }
            double strength = 0.5 * (1.0 - (distance - VANILLA_SPLASH_RANGE) / (SPLASH_EXPERT_RANGE - VANILLA_SPLASH_RANGE));
            for (MobEffectInstance effect : contents.getAllEffects()) {
                if (effect.getEffect().value().isInstantenous()) {
                    effect.getEffect().value().applyInstantenousEffect(thrown, player, target, effect.getAmplifier(), strength);
                } else {
                    int duration = effect.mapDuration(ticks -> (int) (strength * ticks + 0.5));
                    if (duration > 20) {
                        target.addEffect(copy(effect, duration, effect.getAmplifier()), thrown.getEffectSource());
                    }
                }
            }
        }
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && event.getEntity() instanceof AreaEffectCloud cloud && !event.getLevel().isClientSide()
                && cloud.getOwner() instanceof ServerPlayer player && SkillService.hasPerk(player, PerkList.ALCHEMY_SPLASH_EXPERT)) {
            cloud.setRadius(cloud.getRadius() * SPLASH_EXPERT_CLOUD_FACTOR);
            cloud.setRadiusPerTick(-cloud.getRadius() / cloud.getDuration());
        }
    }
}
