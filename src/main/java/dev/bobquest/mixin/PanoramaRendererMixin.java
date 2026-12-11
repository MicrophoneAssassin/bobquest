package dev.bobquest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.systems.RenderSystem;

import dev.bobquest.Bobquest;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.PanoramaRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the Bobquest picture in place of the spinning panorama: behind the title screen, and blurred behind
 * the other menus outside a world. Scaled to cover the window, cropping the edges that don't fit.
 */
@Mixin(PanoramaRenderer.class)
public abstract class PanoramaRendererMixin {
    private static final ResourceLocation BACKGROUND =
            ResourceLocation.fromNamespaceAndPath(Bobquest.MODID, "textures/gui/title_background.png");
    private static final int IMAGE_WIDTH = 1344;
    private static final int IMAGE_HEIGHT = 756;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void bobquest$background(GuiGraphics graphics, int width, int height, float fade, float partialTick,
            CallbackInfo ci) {
        float scale = Math.max((float) width / IMAGE_WIDTH, (float) height / IMAGE_HEIGHT);
        int drawWidth = Math.round(IMAGE_WIDTH * scale);
        int drawHeight = Math.round(IMAGE_HEIGHT * scale);
        int x = (width - drawWidth) / 2;
        int y = (height - drawHeight) / 2;

        graphics.fill(0, 0, width, height, 0xFF000000);
        RenderSystem.enableBlend();
        graphics.setColor(1.0F, 1.0F, 1.0F, fade);
        graphics.blit(BACKGROUND, x, y, drawWidth, drawHeight, 0.0F, 0.0F, IMAGE_WIDTH, IMAGE_HEIGHT,
                IMAGE_WIDTH, IMAGE_HEIGHT);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        ci.cancel();
    }
}
