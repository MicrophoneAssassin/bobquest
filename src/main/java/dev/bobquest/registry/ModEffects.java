package dev.bobquest.registry;

import dev.bobquest.Bobquest;
import dev.bobquest.blessing.Blessing;
import dev.bobquest.blessing.BlessingEffect;
import dev.bobquest.blessing.Blessings;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Mob effects: one per shrine blessing, {@code bobquest:<blessing>_blessing}. */
public final class ModEffects {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Bobquest.MODID);

    static {
        for (Blessing blessing : Blessing.values()) {
            Blessings.bind(blessing, EFFECTS.register(blessing.id() + "_blessing", () -> {
                BlessingEffect effect = new BlessingEffect(blessing);
                switch (blessing) {
                    case STONE -> effect.addAttributeModifier(Attributes.BLOCK_BREAK_SPEED, Bobquest.id("blessing.stone"),
                            Blessings.STONE_BREAK_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
                    case WARD -> effect.addAttributeModifier(Attributes.ARMOR, Bobquest.id("blessing.ward"),
                            Blessings.WARD_ARMOR, AttributeModifier.Operation.ADD_VALUE);
                    case WIND -> effect.addAttributeModifier(Attributes.MOVEMENT_SPEED, Bobquest.id("blessing.wind"),
                            Blessings.WIND_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
                    default -> {
                    }
                }
                return effect;
            }));
        }
    }

    private ModEffects() {
    }

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }
}
