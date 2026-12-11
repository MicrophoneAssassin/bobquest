package dev.bobquest.perk;

import java.util.Map;
import java.util.WeakHashMap;

import dev.bobquest.Bobquest;
import dev.bobquest.cooking.Meals;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Effects of the Cooking perk tree. The cooking pot's Sous Chef speed-up is in CookingPotBlockEntity. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class CookingPerks {
    static final double HOME_COOK_FACTOR = 1.1;
    static final double PRESERVER_FACTOR = 0.2;
    static final double FEAST_RANGE = 8.0;
    static final float TRAIL_RATIONS_FACTOR = 0.85f;

    /** Each player's exhaustion at the end of their last tick, for Trail Rations. */
    private static final Map<ServerPlayer, Float> LAST_EXHAUSTION = new WeakHashMap<>();

    private CookingPerks() {
    }

    // ---- Meal buffs ----

    public static double buffDurationFactor(ServerPlayer player) {
        return SkillService.hasPerk(player, PerkList.COOKING_HOME_COOK) ? HOME_COOK_FACTOR : 1.0;
    }

    public static int buffExtraLevels(ServerPlayer player) {
        return SkillService.hasPerk(player, PerkList.COOKING_GOURMET) ? 1 : 0;
    }

    /** Signature Dish: the buff from your favorite (most cooked) meal lasts until you die. */
    public static boolean buffLastsForever(ServerPlayer player, ItemStack food) {
        if (!SkillService.hasPerk(player, PerkList.COOKING_SIGNATURE_DISH)) {
            return false;
        }
        ResourceLocation favorite = Meals.data(player).favorite();
        return favorite != null && favorite.equals(BuiltInRegistries.ITEM.getKey(food.getItem()));
    }

    public static int maxBuffs(ServerPlayer player) {
        return SkillService.hasPerk(player, PerkList.COOKING_MASTER_CHEF) ? 2 : 1;
    }

    /** Feast: players nearby get the same meal buff. */
    public static void feast(ServerPlayer eater, MobEffectInstance effect) {
        if (!SkillService.hasPerk(eater, PerkList.COOKING_FEAST)) {
            return;
        }
        for (ServerPlayer other : eater.serverLevel().getEntitiesOfClass(ServerPlayer.class,
                eater.getBoundingBox().inflate(FEAST_RANGE), p -> p != eater && p.isAlive() && !p.isSpectator())) {
            if (other.distanceTo(eater) <= FEAST_RANGE) {
                Meals.giveBuff(other, new MobEffectInstance(effect));
            }
        }
    }

    // ---- Eating ----

    /** Preserver: food fills you up 20% more. */
    @SubscribeEvent
    static void onFinishEating(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !SkillService.hasPerk(player, PerkList.COOKING_PRESERVER)) {
            return;
        }
        FoodProperties food = event.getItem().get(DataComponents.FOOD);
        if (food == null || food.nutrition() <= 0) {
            return;
        }
        int extra = Math.max(1, (int) Math.round(food.nutrition() * PRESERVER_FACTOR));
        float saturationModifier = food.saturation() / (food.nutrition() * 2.0f);
        player.getFoodData().eat(extra, saturationModifier);
    }

    /** Iron Stomach: harmful effects from food (raw chicken, rotten flesh, pufferfish) don't take hold. */
    @SubscribeEvent
    static void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isUsingItem()
                && player.getUseItem().has(DataComponents.FOOD)
                && event.getEffectInstance().getEffect().value().getCategory() == MobEffectCategory.HARMFUL
                && SkillService.hasPerk(player, PerkList.COOKING_IRON_STOMACH)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Trail Rations: 15% of each tick's new exhaustion is taken back. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        FoodData food = player.getFoodData();
        float now = food.getExhaustionLevel();
        Float before = LAST_EXHAUSTION.get(player);
        if (before != null && now > before && SkillService.hasPerk(player, PerkList.COOKING_TRAIL_RATIONS)) {
            now = before + (now - before) * TRAIL_RATIONS_FACTOR;
            food.setExhaustion(now);
        }
        LAST_EXHAUSTION.put(player, now);
    }
}
