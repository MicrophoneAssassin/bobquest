package dev.bobquest.client;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import dev.bobquest.Bobquest;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** The key that opens the skills screen (K by default, changeable in Controls). */
public final class SkillKeys {
    public static final KeyMapping OPEN_SKILLS = new KeyMapping("key.bobquest.skills", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.bobquest");

    private SkillKeys() {
    }

    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        @SubscribeEvent
        static void onRegister(RegisterKeyMappingsEvent event) {
            event.register(OPEN_SKILLS);
        }
    }

    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
    static final class Ticks {
        @SubscribeEvent
        static void onTick(ClientTickEvent.Post event) {
            Minecraft minecraft = Minecraft.getInstance();
            while (OPEN_SKILLS.consumeClick()) {
                if (minecraft.screen == null && minecraft.player != null) {
                    minecraft.setScreen(new SkillsScreen());
                }
            }
        }
    }
}
