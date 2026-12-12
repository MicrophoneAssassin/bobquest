package dev.bobquest.client;

import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * What Bobquest's screens share so they work without a mouse: with the arrow keys, or a controller
 * mod such as Controlify, which moves the same vanilla focus. Anything that can be clicked has to be
 * a widget ({@link SpotButton} for things the screen draws itself).
 */
abstract class BobquestScreen extends Screen {
    /** Behind everything a screen draws: dark enough to read dim text on, whatever the world looks like. */
    private static final int BACKING = 0xE0101010;

    /** Whether the focus was last moved by keys or a controller, rather than by clicking something. */
    private boolean movedByKeys;

    BobquestScreen(Component title) {
        super(title);
    }

    /** Whether a widget should look picked out: the mouse is over it, or keys or a controller chose it. */
    boolean lit(AbstractWidget widget) {
        return widget.isHovered() || chosen(widget);
    }

    /** Whether keys or a controller are on this widget. */
    boolean chosen(AbstractWidget widget) {
        return movedByKeys && widget.isFocused();
    }

    @Override
    protected void changeFocus(ComponentPath path) {
        movedByKeys = true;
        super.changeFocus(path);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        movedByKeys = false;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /**
     * Rebuilds the screen, staying on the same button instead of jumping to the first. If it's gone, the
     * first it is: the closest one could be something a second press shouldn't buy.
     */
    @Override
    protected void rebuildWidgets() {
        AbstractWidget before = getFocused() instanceof AbstractWidget w ? w : null;
        super.rebuildWidgets();
        // Focus is only set again after a rebuild when keys or a controller are in use; a text box keeps it either way.
        if (before == null || (getFocused() == null && !(before instanceof EditBox))) {
            return;
        }
        AbstractWidget same = null;
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget w && w.getClass() == before.getClass()
                    && w.getMessage().equals(before.getMessage())
                    && (same == null || distance(w, before) < distance(same, before))) {
                same = w;
            }
        }
        if (same != null) {
            clearFocus();
            setFocused(same);
        }
    }

    private static int distance(AbstractWidget a, AbstractWidget b) {
        return Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY());
    }

    /**
     * The window behind a screen's text, kept on screen when the contents run past it. Call it from
     * {@code renderBackground}, so it's under the buttons, and cover everything the screen writes.
     */
    void backing(GuiGraphics graphics, int left, int top, int right, int bottom) {
        left = Math.max(0, left);
        top = Math.max(0, top);
        right = Math.min(width, right);
        bottom = Math.min(height, bottom);
        graphics.fill(left, top, right, bottom, BACKING);
        graphics.renderOutline(left, top, right - left, bottom - top, SkillsScreen.BORDER);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        // Greyed-out buttons (the open tab) don't show focus, which would leave you lost after picking one.
        if (getFocused() instanceof AbstractWidget w && !w.active && chosen(w)) {
            graphics.renderOutline(w.getX(), w.getY(), w.getWidth(), w.getHeight(), SkillsScreen.WHITE);
        }
    }
}
