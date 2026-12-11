package dev.bobquest.client;

import java.util.Map;

import dev.bobquest.Bobquest;
import dev.bobquest.cooking.CookingPotBlock;
import dev.bobquest.registry.ModBlocks;
import net.minecraft.client.renderer.BiomeColors;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Colors for meal contents (item layer 1) and the liquid in a cooking pot. */
@EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientCookingEvents {
    static final Map<String, Integer> MEAL_COLORS = Map.of(
            "hearty_stew", 0x8B4A2B,
            "miners_broth", 0xB08850,
            "seaside_chowder", 0xE8E0C8,
            "hunters_ragout", 0x9A3A2A,
            "foragers_salad", 0x6FAF3A,
            "spiced_pork", 0xD06A3A,
            "honey_chicken", 0xE8A830,
            "glowberry_porridge", 0xF0C860,
            "fireroot_chili", 0xC0281E,
            "kelp_noodle_soup", 0x4E8A4A);
    static final int STEW_COLOR = 0x9C6B3C;
    static final int WATER_COLOR = 0x3F76E4;

    private ClientCookingEvents() {
    }

    @SubscribeEvent
    static void onItemColors(RegisterColorHandlersEvent.Item event) {
        ModBlocks.MEALS.forEach((id, meal) -> {
            int color = 0xFF000000 | MEAL_COLORS.getOrDefault(id, STEW_COLOR);
            event.register((stack, tint) -> tint == 1 ? color : 0xFFFFFFFF, meal.get());
        });
    }

    @SubscribeEvent
    static void onBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> {
            if (state.getValue(CookingPotBlock.STAGE) == 2) {
                return 0xFF000000 | STEW_COLOR;
            }
            return 0xFF000000 | (level != null && pos != null ? BiomeColors.getAverageWaterColor(level, pos) : WATER_COLOR);
        }, ModBlocks.COOKING_POT.get());
    }
}
