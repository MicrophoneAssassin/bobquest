package dev.bobquest.client;

import dev.bobquest.Bobquest;
import dev.bobquest.blessing.Blessing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Writes a blessing's name over two lines in the inventory's effect list, where the longer ones
 * don't fit on one. The second line is otherwise the time left, which blessings don't have.
 */
@EventBusSubscriber(modid = Bobquest.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientBlessingEvents {
    /** Narrow enough that every "Blessing of ..." breaks after "of", so they all look alike. */
    private static final int NAME_WIDTH = 70;

    private ClientBlessingEvents() {
    }

    @SubscribeEvent
    static void onRegisterExtensions(RegisterClientExtensionsEvent event) {
        IClientMobEffectExtensions twoLines = new IClientMobEffectExtensions() {
            @Override
            public boolean renderInventoryText(MobEffectInstance instance, EffectRenderingInventoryScreen<?> screen,
                                               GuiGraphics graphics, int x, int y, int blitOffset) {
                Font font = Minecraft.getInstance().font;
                int lineY = y + 6;
                for (FormattedCharSequence line : font.split(instance.getEffect().value().getDisplayName(), NAME_WIDTH)) {
                    graphics.drawString(font, line, x + 28, lineY, 0xFFFFFF);
                    lineY += 10;
                }
                return true;
            }
        };
        for (Blessing blessing : Blessing.values()) {
            event.registerMobEffect(twoLines, blessing.effect().value());
        }
    }
}
