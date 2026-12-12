package dev.bobquest.client;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import dev.bobquest.Bobquest;
import dev.bobquest.ClientConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.settings.KeyModifier;

/**
 * The first time a player joins a world with JourneyMap installed, hides its minimap and moves its
 * map key from J to M. Only once, so whatever the player changes afterwards stays.
 */
@EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
public final class JourneyMapDefaults {
    private static final String MAP_KEY = "key.journeymap.map_toggle_alt";

    private JourneyMapDefaults() {
    }

    @SubscribeEvent
    static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        if (!ModList.get().isLoaded("journeymap") || ClientConfig.JOURNEYMAP_DEFAULTS_APPLIED.get()) {
            return;
        }
        moveMapKey();
        hideMinimaps();
        // Set even if something failed: a JourneyMap we don't understand shouldn't be retried on every join.
        ClientConfig.JOURNEYMAP_DEFAULTS_APPLIED.set(true);
        ClientConfig.JOURNEYMAP_DEFAULTS_APPLIED.save();
    }

    /** Leaves the key alone if the player already picked their own. */
    private static void moveMapKey() {
        Minecraft minecraft = Minecraft.getInstance();
        for (KeyMapping key : minecraft.options.keyMappings) {
            if (key.getName().equals(MAP_KEY) && key.isDefault()) {
                key.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_M));
                KeyMapping.resetMapping();
                minecraft.options.save();
            }
        }
    }

    /**
     * Turns off JourneyMap's own "enabled" setting in both minimap presets. The plugin API's
     * toggleMinimap isn't used: it is a separate switch that the player's minimap key can't undo.
     * Reflection, because these classes aren't in the API jar and may change.
     */
    private static void hideMinimaps() {
        try {
            Class<?> type = Class.forName("journeymap.client.JourneymapClient");
            Object client = type.getMethod("getInstance").invoke(null);
            for (String getter : new String[] {"getMiniMapProperties1", "getMiniMapProperties2"}) {
                Object properties = type.getMethod(getter).invoke(client);
                Object enabled = properties.getClass().getField("enabled").get(properties);
                enabled.getClass().getMethod("set", Boolean.class).invoke(enabled, false);
                properties.getClass().getMethod("save").invoke(properties);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Bobquest.LOGGER.warn("Couldn't hide JourneyMap's minimap", e);
        }
    }
}
