package dev.bobquest.client;

import org.jetbrains.annotations.Nullable;

import dev.bobquest.Bobquest;
import dev.bobquest.network.RegionEnteredPayload;
import dev.bobquest.region.RegionBorders;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * The name and danger of the region the player is now in, a line above vanilla's message over the hotbar.
 * That message itself won't do: it runs out behind the loading screen, and skill XP replaces it.
 */
public final class RegionBanner {
    private static final long SHOW_MILLIS = 5000;
    private static final long FADE_MILLIS = 1000;
    /** The most one frame counts for, so the stutter after loading doesn't use the time up. */
    private static final long FRAME_MILLIS = 100;
    private static final int LINE = 14;

    @Nullable
    private static RegionEnteredPayload showing;
    private static long left;
    private static long lastFrame;

    private RegionBanner() {
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        long now = Util.getMillis();
        long passed = Math.min(now - lastFrame, FRAME_MILLIS);
        lastFrame = now;
        RegionEnteredPayload region = RegionEnteredPayload.latest;
        // Waits, without using up its time, while a screen (the loading one too) is in front.
        if (region == null || minecraft.screen != null || minecraft.getOverlay() != null || minecraft.options.hideGui) {
            return;
        }
        if (region != showing) {
            showing = region;
            left = SHOW_MILLIS;
        } else {
            left -= passed;
        }
        if (left <= 0) {
            RegionEnteredPayload.latest = null;
            showing = null;
            return;
        }
        int alpha = (int) Math.min(255, left * 255 / FADE_MILLIS);
        if (alpha <= 8) {
            return; // the font draws nearly clear text as solid
        }
        Component text = Component.translatable("bobquest.region.entering",
                Component.literal(region.name()).withStyle(ChatFormatting.GOLD), RegionBorders.danger(region.danger()));
        int width = minecraft.font.width(text);
        // The same height as vanilla's message, which moves up for extra rows of hearts, and then a line higher.
        int above = Math.max(Math.max(minecraft.gui.leftHeight, minecraft.gui.rightHeight) + 9, 68) + 4 + LINE;
        graphics.drawStringWithBackdrop(minecraft.font, text, (graphics.guiWidth() - width) / 2, graphics.guiHeight() - above, width,
                FastColor.ARGB32.color(alpha, -1));
    }

    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        @SubscribeEvent
        static void onRegister(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.OVERLAY_MESSAGE, Bobquest.id("region_banner"), RegionBanner::render);
        }
    }

    @EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT)
    static final class Leaving {
        @SubscribeEvent
        static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            RegionEnteredPayload.latest = null;
        }
    }
}
