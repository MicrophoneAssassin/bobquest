package dev.bobquest.cooking;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.perk.CookingPerks;
import dev.bobquest.registry.ModAttachments;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/** Meal buffs: eating a food in the meal buff data map gives its effect, one meal buff at a time. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Meals {
    private Meals() {
    }

    public static CookingData data(Player player) {
        return player.getData(ModAttachments.COOKING);
    }

    @SubscribeEvent
    static void onFinishEating(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ate(player, event.getItem());
        }
    }

    public static void ate(ServerPlayer player, ItemStack food) {
        MealBuff buff = MealBuff.of(food);
        if (buff == null) {
            return;
        }
        MobEffectInstance effect = buff.instance(CookingPerks.buffDurationFactor(player), CookingPerks.buffExtraLevels(player),
                CookingPerks.buffLastsForever(player, food));
        giveBuff(player, effect);
        CookingPerks.feast(player, buff.instance(CookingPerks.buffDurationFactor(player), CookingPerks.buffExtraLevels(player), false));
    }

    /**
     * Gives a meal buff. Eating the same buff again refreshes it; otherwise, at the limit, the
     * oldest meal buff ends to make room.
     */
    public static void giveBuff(ServerPlayer player, MobEffectInstance effect) {
        List<ResourceLocation> buffs = data(player).buffs();
        // Forget buffs that already ended (ran out, milk, death).
        buffs.removeIf(id -> BuiltInRegistries.MOB_EFFECT.getHolder(id).map(h -> !player.hasEffect(h)).orElse(true));
        ResourceLocation id = effect.getEffect().unwrapKey().orElseThrow().location();
        if (buffs.remove(id)) {
            player.removeEffect(effect.getEffect());
        }
        while (buffs.size() >= CookingPerks.maxBuffs(player)) {
            BuiltInRegistries.MOB_EFFECT.getHolder(buffs.remove(0)).ifPresent(player::removeEffect);
        }
        player.addEffect(effect);
        buffs.add(id);
    }

    /** Current meal buffs, oldest first. */
    public static List<ResourceLocation> buffs(Player player) {
        return List.copyOf(data(player).buffs());
    }
}
