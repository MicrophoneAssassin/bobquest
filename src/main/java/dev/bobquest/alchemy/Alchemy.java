package dev.bobquest.alchemy;

import dev.bobquest.registry.ModAttachments;
import dev.bobquest.skill.SkillEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Per-player alchemy knowledge, and tasting ingredients to learn their effects. */
public final class Alchemy {
    /** Ticks before the same ingredient can be tasted again. */
    static final int TASTE_COOLDOWN = 20;

    private Alchemy() {
    }

    /** Works on both sides: the client has its own player's data through sync. */
    public static AlchemyData data(Player player) {
        return player.getData(ModAttachments.ALCHEMY);
    }

    public static void changed(ServerPlayer player) {
        player.syncData(ModAttachments.ALCHEMY.get());
    }

    /**
     * Tasting a non-food ingredient: uses one up (outside creative), gives a short dose of its
     * effect and teaches it. Food ingredients go through {@link #ate} instead.
     */
    public static void taste(ServerPlayer player, ItemStack stack) {
        IngredientEffect effect = IngredientEffect.of(stack);
        if (effect == null) {
            return;
        }
        player.getCooldowns().addCooldown(stack.getItem(), TASTE_COOLDOWN);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS,
                0.5f, 0.9f + player.getRandom().nextFloat() * 0.2f);
        ItemStack tasted = stack.copyWithCount(1);
        stack.consume(1, player);
        ate(player, tasted);
    }

    /** After eating or tasting an ingredient. */
    public static void ate(ServerPlayer player, ItemStack stack) {
        IngredientEffect effect = IngredientEffect.of(stack);
        if (effect == null) {
            return;
        }
        player.addEffect(effect.tasteEffect());
        SkillEvents.discoverIngredient(player, stack.getItem());
    }
}
