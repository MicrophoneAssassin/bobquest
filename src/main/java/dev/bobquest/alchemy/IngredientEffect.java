package dev.bobquest.alchemy;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.registry.ModDataMaps;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Data map value (data/bobquest/data_maps/item/ingredient.json): the one hidden effect an
 * alchemy ingredient has. {@code seconds} is how long a plain potion of it lasts; when left
 * out it is 3 minutes for helpful effects, 45 seconds for harmful ones and 90 for the rest.
 */
public record IngredientEffect(Holder<MobEffect> effect, Optional<Integer> seconds) {
    public static final Codec<IngredientEffect> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(IngredientEffect::effect),
            Codec.intRange(1, 3600).optionalFieldOf("seconds").forGetter(IngredientEffect::seconds)
    ).apply(instance, IngredientEffect::new));

    /** Eating or tasting an ingredient gives a taste of its effect for this long. */
    public static final int TASTE_TICKS = 100;

    public static IngredientEffect of(Item item) {
        return item.builtInRegistryHolder().getData(ModDataMaps.INGREDIENT);
    }

    public static IngredientEffect of(ItemStack stack) {
        return stack.isEmpty() ? null : of(stack.getItem());
    }

    public MobEffectCategory category() {
        return effect.value().getCategory();
    }

    public int baseTicks() {
        if (effect.value().isInstantenous()) {
            return 1;
        }
        int defaultSeconds = switch (category()) {
            case BENEFICIAL -> 180;
            case HARMFUL -> 45;
            case NEUTRAL -> 90;
        };
        return seconds.orElse(defaultSeconds) * 20;
    }

    /** The effect a brewed potion gets from this ingredient. */
    public MobEffectInstance potionEffect(AlchemyBrewing.Upgrade upgrade) {
        int ticks = baseTicks();
        int amplifier = 0;
        if (!effect.value().isInstantenous()) {
            if (upgrade == AlchemyBrewing.Upgrade.EXTENDED) {
                ticks = (int) (ticks * AlchemyBrewing.EXTEND_FACTOR);
            } else if (upgrade == AlchemyBrewing.Upgrade.AMPLIFIED) {
                ticks = (int) (ticks * AlchemyBrewing.AMPLIFY_DURATION_FACTOR);
            }
        }
        if (upgrade == AlchemyBrewing.Upgrade.AMPLIFIED) {
            amplifier = 1;
        }
        return new MobEffectInstance(effect, ticks, amplifier);
    }

    /** The short effect from eating the ingredient. */
    public MobEffectInstance tasteEffect() {
        return new MobEffectInstance(effect, effect.value().isInstantenous() ? 1 : TASTE_TICKS, 0);
    }
}
