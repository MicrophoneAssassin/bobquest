package dev.bobquest.blessing;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.EffectCure;

import java.util.Set;

/**
 * The mob effect behind a blessing. It has no cures, so only death or another shrine ends it.
 * Night and Hearth act every tick here; the others are attribute modifiers or are checked where
 * they apply (see {@link Blessings}).
 */
public class BlessingEffect extends MobEffect {
    /** Night vision is topped up to this when it runs below {@link #NIGHT_VISION_REFRESH}; vanilla flickers under 200. */
    static final int NIGHT_VISION_TICKS = 400;
    static final int NIGHT_VISION_REFRESH = 220;

    private final Blessing blessing;

    public BlessingEffect(Blessing blessing) {
        super(MobEffectCategory.BENEFICIAL, blessing.color());
        this.blessing = blessing;
    }

    public Blessing blessing() {
        return blessing;
    }

    @Override
    public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance effectInstance) {
        // None: not milk, not a totem.
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return blessing == Blessing.NIGHT || blessing == Blessing.HEARTH;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) {
            return true;
        }
        if (blessing == Blessing.NIGHT) {
            MobEffectInstance vision = entity.getEffect(MobEffects.NIGHT_VISION);
            if (vision == null || (!vision.isInfiniteDuration() && vision.getDuration() < NIGHT_VISION_REFRESH)) {
                entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHT_VISION_TICKS, 0, true, false, false));
            }
        } else if (blessing == Blessing.HEARTH && entity.tickCount % Blessings.HEARTH_INTERVAL == 0
                && entity.getHealth() < entity.getMaxHealth()
                && (!(entity instanceof Player player) || player.getFoodData().getFoodLevel() > Blessings.HEARTH_MIN_FOOD)) {
            entity.heal(Blessings.HEARTH_HEAL);
        }
        return true;
    }
}
