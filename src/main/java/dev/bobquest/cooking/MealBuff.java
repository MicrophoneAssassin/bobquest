package dev.bobquest.cooking;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.registry.ModDataMaps;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;

/**
 * Data map value (data/bobquest/data_maps/item/meal_buff.json): eating this food gives a meal
 * buff. A player has one meal buff at a time (two with Master Chef); a new one replaces the oldest.
 */
public record MealBuff(Holder<MobEffect> effect, int amplifier, int seconds) {
    public static final Codec<MealBuff> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(MealBuff::effect),
            Codec.intRange(0, 9).optionalFieldOf("amplifier", 0).forGetter(MealBuff::amplifier),
            Codec.intRange(1, 3600).fieldOf("seconds").forGetter(MealBuff::seconds)
    ).apply(instance, MealBuff::new));

    public static MealBuff of(ItemStack stack) {
        return stack.isEmpty() ? null : stack.getItemHolder().getData(ModDataMaps.MEAL_BUFF);
    }

    public MobEffectInstance instance(double durationFactor, int extraLevels, boolean forever) {
        int ticks = forever ? MobEffectInstance.INFINITE_DURATION : (int) Math.round(seconds * 20 * durationFactor);
        return new MobEffectInstance(effect, ticks, amplifier + extraLevels);
    }
}
