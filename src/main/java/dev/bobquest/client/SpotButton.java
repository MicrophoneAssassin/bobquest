package dev.bobquest.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * A button that draws nothing itself: the screen draws the card, perk or role it covers. Being a real
 * widget is what lets the arrow keys, controller mods and the narrator reach it.
 */
class SpotButton extends AbstractButton {
    private final Runnable action;

    SpotButton(int x, int y, int width, int height, Component name, Runnable action) {
        super(x, y, width, height, name);
        this.action = action;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The screen draws it.
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
