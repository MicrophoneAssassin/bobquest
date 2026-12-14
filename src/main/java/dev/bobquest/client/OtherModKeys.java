package dev.bobquest.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import dev.bobquest.Bobquest;
import dev.bobquest.ClientConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.settings.KeyModifier;

/**
 * Moves keys of other mods in the modpack that are already taken by Bobquest, Iron's Spells or each other.
 * Once per key, the first time a player joins a world with that mod, so whatever the player changes afterwards stays.
 */
@EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
public final class OtherModKeys {
    /** Key name to its new key; the comments say what it was and what it clashed with. */
    private static final Map<String, Integer> NEW_KEYS = Map.of(
            "key.callhorse.desc", GLFW.GLFW_KEY_H, // V, cast a spell
            "key.sethorse.desc", GLFW.GLFW_KEY_U, // O, party
            "key.showstats.desc", GLFW.GLFW_KEY_Y, // K, skills
            "key.astikorcartsredux.action", GLFW.GLFW_KEY_N, // R, pick a spell
            "key.astikorcartsredux.slow", GLFW.GLFW_KEY_I, // Z, ping
            "key.smallships.ship_sail", GLFW.GLFW_KEY_X, // R, pick a spell
            "key.corpse.death_history", GLFW.GLFW_KEY_SEMICOLON, // U, set horse
            "key.journeymap.create_waypoint", GLFW.GLFW_KEY_APOSTROPHE); // B, open backpack

    private OtherModKeys() {
    }

    @SubscribeEvent
    static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        Minecraft minecraft = Minecraft.getInstance();
        List<String> done = new ArrayList<>(ClientConfig.MOVED_KEYS.get());
        boolean changed = false;
        for (KeyMapping key : minecraft.options.keyMappings) {
            Integer newKey = NEW_KEYS.get(key.getName());
            if (newKey == null || done.contains(key.getName())) {
                continue;
            }
            // A key the player already picked themselves stays.
            if (key.isDefault()) {
                key.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.Type.KEYSYM.getOrCreate(newKey));
            }
            done.add(key.getName());
            changed = true;
        }
        if (changed) {
            KeyMapping.resetMapping();
            minecraft.options.save();
            ClientConfig.MOVED_KEYS.set(done);
            ClientConfig.MOVED_KEYS.save();
        }
    }
}
